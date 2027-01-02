package com.sharmadhiraj.giko.setup

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.util.Log
import androidx.core.content.edit
import com.sharmadhiraj.giko.BuildConfig
import com.sharmadhiraj.giko.MainActivity
import io.github.muntashirakon.adb.AdbPairingRequiredException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.ServerSocket
import java.security.SecureRandom

/** RESTRICTED: connected, but the phone's maker holds the needed rights back until one more switch is on. */
enum class PhoneState { NOT_PAIRED, CONNECTING, RESTRICTED, READY, NOT_CONNECTED }

/** The phone as the agent sees it: paired once, then connected again without help whenever that is possible. */
class Phone(private val context: Context) {
    private val store = context.getSharedPreferences("phone", Context.MODE_PRIVATE)
    private val adb by lazy { AdbLink(context) }
    private val connecting = Mutex()
    private var bridge: BrowserBridge? = null
    private val currentState = MutableStateFlow(if (store.getBoolean(PAIRED, false)) PhoneState.NOT_CONNECTED else PhoneState.NOT_PAIRED)
    val state: StateFlow<PhoneState> get() = currentState

    /** Set while the phone is ready. */
    lateinit var helper: HelperClient
        private set

    val hasWifi: Boolean
        get() {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            return manager.allNetworks.any {
                manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }

    private val hasDeveloperOptions: Boolean
        get() = Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1

    /** Some phones may keep this setting to themselves: then it counts as off, and the setup still says what to do. */
    val isWirelessDebuggingOn: Boolean
        get() = runCatching { Settings.Global.getInt(context.contentResolver, WIRELESS_DEBUGGING, 0) == 1 }.getOrDefault(false)

    val setupStep: SetupStep get() = nextStep(hasWifi, hasDeveloperOptions, isWirelessDebuggingOn)

    /** The port that passes the browser on, or 0 while there is no adb connection. */
    val browserPort: Int get() = if (adb.isConnected) bridge?.port ?: 0 else 0

    suspend fun pair(host: String, port: Int, code: String) = withContext(Dispatchers.IO) {
        check(adb.pair(host, port, code)) { "The phone did not accept the code" }
        store.edit { putBoolean(PAIRED, true) }
    }

    /** Makes the helper and the browser bridge ready. Returns false when the phone needs the person. */
    suspend fun connect(): Boolean = connecting.withLock {
        withContext(Dispatchers.IO) {
            if (!store.getBoolean(PAIRED, false)) return@withContext false
            if (currentState.value != PhoneState.READY) currentState.value = PhoneState.CONNECTING
            val hasAdb = runCatching { connectAdb() }.onFailure(::onAdbFailure).isSuccess
            val hasHelper = isHelperRunning() || hasAdb && runCatching { startHelper() }.onFailure { Log.w(TAG, "Helper not started", it) }.getOrDefault(false)
            if (hasHelper && hasAdb) openBridge()
            val mayTouch = hasHelper && runCatching { helper.text("mayTouch") }.getOrNull() != "false"
            if (mayTouch && !hasSettingsAccess) runCatching { helper.text("allow", "package" to context.packageName) }
            currentState.value = when {
                mayTouch -> PhoneState.READY
                hasHelper -> PhoneState.RESTRICTED
                store.getBoolean(PAIRED, false) -> PhoneState.NOT_CONNECTED
                else -> PhoneState.NOT_PAIRED
            }
            mayTouch
        }
    }

    /** Brings the app back to the front after the person typed the code over the system settings. Android's own process keeps the output of `am` open,
     * and the answer would never end: so it gets none. */
    suspend fun returnToApp() = withContext(Dispatchers.IO) {
        runCatching { adb.run("cmd statusbar collapse; am start -n ${context.packageName}/${MainActivity::class.java.name} </dev/null >/dev/null 2>&1") }
            .onFailure { Log.w(TAG, "Could not return to the app", it) }
    }

    /** The token changes with every helper, and the bridge has to know the current one. */
    private fun openBridge() {
        if (bridge?.token == token) return
        bridge?.close()
        bridge = BrowserBridge(adb, token)
    }

    private suspend fun connectAdb() {
        if (adb.isConnected) return
        turnOnWirelessDebugging()
        adb.connectTls(context, FIND_PORT_MILLIS)
        check(adb.isConnected) { "Wireless debugging is off" }
    }

    private val hasSettingsAccess get() = context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    private suspend fun turnOnWirelessDebugging() {
        check(hasWifi) { "No Wi-Fi" }
        if (!hasSettingsAccess || isWirelessDebuggingOn) return
        Settings.Global.putInt(context.contentResolver, WIRELESS_DEBUGGING, 1)
        delay(TURN_ON_MILLIS)
    }

    private fun isHelperRunning(): Boolean {
        val port = store.getInt(PORT, 0)
        if (port == 0) return false
        val client = HelperClient(port, token)
        val isCurrent = runCatching { client.text("ping", timeoutMillis = PING_MILLIS) == build }.getOrDefault(false)
        if (isCurrent) helper = client
        return isCurrent
    }

    private suspend fun startHelper(): Boolean {
        val port = ServerSocket(0).use { it.localPort }
        store.edit(commit = true) {
            putInt(PORT, port)
            putString(TOKEN, newToken())
        }
        val apk = context.applicationInfo.sourceDir
        val output = adb.run(
            "kill \$(pidof $HELPER_NAME) 2>/dev/null; read -r TOKEN || exit; export TOKEN; CLASSPATH=$apk nohup setsid app_process /system/bin " +
                "--nice-name=$HELPER_NAME ${BuildConfig.APPLICATION_ID}.helper.HelperMain $port $build </dev/null >$HELPER_LOG 2>&1 & " +
                WAIT_UNTIL_DETACHED,
            input = "$token\n",
        )
        repeat(START_TRIES) {
            delay(START_TRY_MILLIS)
            if (isHelperRunning()) return true
        }
        Log.w(TAG, "Helper does not answer: $output ${adb.run("tail -5 $HELPER_LOG")}")
        return false
    }

    private fun onAdbFailure(error: Throwable) {
        Log.w(TAG, "No adb connection", error)
        if (error is AdbPairingRequiredException) store.edit { putBoolean(PAIRED, false) }
    }

    private val token: String get() = store.getString(TOKEN, "").orEmpty()

    private fun newToken() = ByteArray(24).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }

    private val build: String
        get() = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()

    private companion object {
        const val TAG = "Giko"
        const val PAIRED = "paired"
        const val PORT = "port"
        const val TOKEN = "token"
        const val HELPER_NAME = "giko_helper"
        const val HELPER_LOG = "/data/local/tmp/giko.log"

        /** The phone ends everything a command started when the command itself ends too early. */
        const val WAIT_UNTIL_DETACHED = "for i in 1 2 3 4 5 6 7 8 9 10; do sleep 0.3; pidof $HELPER_NAME && break; done; sleep 0.3"
        const val WIRELESS_DEBUGGING = "adb_wifi_enabled"
        const val TURN_ON_MILLIS = 1_500L
        const val FIND_PORT_MILLIS = 8_000L
        const val PING_MILLIS = 1_500
        const val START_TRIES = 30
        const val START_TRY_MILLIS = 200L
    }
}
