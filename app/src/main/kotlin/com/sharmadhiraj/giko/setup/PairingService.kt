package com.sharmadhiraj.giko.setup

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.IBinder
import android.util.Log
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.Notifications
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.ready.ReadyService
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.SocketException

/**
 * Takes the phone's pairing code in a notification, because leaving the window with the code closes it. Until then the notification names the next
 * tap in the settings. It goes away with Cancel, with a swipe, with the app, and by itself after a while.
 */
class PairingService : Service() {
    private enum class Moment { SWITCH_ON, OPEN_WINDOW, TYPE_CODE, CONNECTING }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val phone get() = (application as App).phone
    private var finder: AdbMdns? = null
    private var host = ""
    private var port = 0
    private var isConnecting = false
    private var problem = ""
    private var shown: Moment? = null
    private var opening: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val typed = intent?.let(RemoteInput::getResultsFromIntent)?.getCharSequence(CODE)
        when {
            intent?.action == CANCEL -> stopSelf()
            intent?.action == OPEN_PANEL -> openNotifications()
            typed != null -> onTyped(typed)
            else -> start()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        finder?.stop()
        scope.cancel()
    }

    private fun start() {
        showAgain()
        if (finder != null) return
        search()
        scope.launch {
            repeat(WAIT_SECONDS) { second ->
                delay(1_000)
                if (shown == Moment.OPEN_WINDOW && second % SEARCH_SECONDS == 0) search()
                update()
            }
            if (!isConnecting) stopSelf()
        }
    }

    /** One search does not report a second window: to Android it is the first one, which it remembers for two minutes. So the search starts anew. */
    private fun search() {
        finder?.stop()
        finder = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { address, foundPort ->
            scope.launch { onPairingWindow(address?.hostAddress, foundPort) }
        }.also { it.start() }
    }

    /** A port of -1 means that the window was closed, and its code with it. */
    private fun onPairingWindow(foundHost: String?, foundPort: Int) {
        host = foundHost.orEmpty()
        port = if (foundHost == null) 0 else maxOf(foundPort, 0)
        update()
    }

    private fun onTyped(typed: CharSequence) {
        val code = pairingCode(typed)
        opening?.cancel()
        when {
            port == 0 -> showAgain()
            code == null -> {
                problem = "The code has 6 digits."
                showAgain()
            }
            else -> pair(code)
        }
    }

    private fun pair(code: String) {
        isConnecting = true
        problem = ""
        update()
        scope.launch {
            val failure = runCatching { phone.pair(host, port, code) }.exceptionOrNull()
            if (failure != null) {
                Log.w(TAG, "Not paired", failure)
                isConnecting = false
                val isWindowClosed = failure is SocketException
                problem = if (isWindowClosed) "That code is no longer valid." else "That code did not work."
                if (isWindowClosed) port = 0
                showAgain()
                return@launch
            }
            phone.connect()
            stopForeground(STOP_FOREGROUND_REMOVE)
            phone.returnToApp()
            stopSelf()
        }
    }

    private fun showAgain() {
        shown = null
        update()
    }

    private fun update() {
        val moment = when {
            isConnecting -> Moment.CONNECTING
            port > 0 -> Moment.TYPE_CODE
            phone.isWirelessDebuggingOn -> Moment.OPEN_WINDOW
            else -> Moment.SWITCH_ON
        }
        if (moment == shown) return
        shown = moment
        when (moment) {
            Moment.SWITCH_ON -> show("Switch it on", "Use the switch at the top of this page.")
            Moment.OPEN_WINDOW -> show("Now pair", "Tap \"Pair device with pairing code\".")
            Moment.TYPE_CODE -> {
                show("Type the 6 digits here", "Open this with its arrow, then tap Enter code.", "Tap Enter code. Swipe up to see the digits again.", codeField())
                openNotificationsSoon()
            }
            Moment.CONNECTING -> show("Connecting", "One moment.")
        }
    }

    /** Not at once: the panel covers the digits, and the person has to read them first. */
    private fun openNotificationsSoon() {
        opening?.cancel()
        opening = scope.launch {
            delay(READ_CODE_MILLIS)
            if (shown == Moment.TYPE_CODE) openNotifications()
        }
    }

    /** Android has no official call for this. Where it is missing, the person pulls the panel down. */
    @Suppress("WrongConstant", "PrivateApi")
    private fun openNotifications() {
        runCatching { Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(getSystemService("statusbar")) }
            .onFailure { Log.w(TAG, "Could not open the notifications", it) }
    }

    private fun codeField(): Notification.Action {
        val input = RemoteInput.Builder(CODE).setLabel("6 digits").build()
        val reply = PendingIntent.getService(
            this, 0, Intent(this, PairingService::class.java), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_giko), "Enter code", reply).addRemoteInput(input).build()
    }

    /** [openText] replaces the text when the notification is open. */
    private fun show(title: String, text: String, openText: String = text, action: Notification.Action? = null) {
        val cancel = command(CANCEL, 1)
        val notification = Notifications.build(this, Notifications.QUESTIONS, title, "$problem $text".trim()).setOngoing(false).setDeleteIntent(cancel)
            .setStyle(Notification.BigTextStyle().bigText("$problem $openText".trim()))
            .setContentIntent(if (action == null) null else command(OPEN_PANEL, 2)).apply { action?.let(::addAction) }
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_giko), "Cancel", cancel).build()).build()
        startForeground(Notifications.PAIRING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    private fun command(action: String, code: Int) =
        PendingIntent.getService(this, code, Intent(this, PairingService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE)

    companion object {
        private const val TAG = "Giko"
        private const val CODE = "code"
        private const val CANCEL = "cancel"
        private const val OPEN_PANEL = "open"
        private const val WAIT_SECONDS = 600
        private const val SEARCH_SECONDS = 3
        private const val READ_CODE_MILLIS = 4_000L

        fun start(context: Context) {
            ReadyService.rest(context)
            context.startForegroundService(Intent(context, PairingService::class.java))
        }
    }
}
