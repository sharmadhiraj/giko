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
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.Notifications
import com.sharmadhiraj.giko.R
import io.github.muntashirakon.adb.android.AdbMdns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Waits for the phone's pairing window and takes its code in a notification, because leaving that window closes it. */
class PairingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var finder: AdbMdns? = null
    private var host = ""
    private var port = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val code = intent?.let(RemoteInput::getResultsFromIntent)?.getCharSequence(CODE)?.filter(Char::isDigit)?.toString()
        when {
            code != null -> pair(code)
            finder == null -> waitForPairingWindow()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        finder?.stop()
        scope.cancel()
    }

    private fun waitForPairingWindow() {
        show("Waiting for the code", "Turn on Wireless debugging, then tap \"Pair device with pairing code\".")
        finder = AdbMdns(this, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { address, foundPort ->
            scope.launch { onPairingWindow(address?.hostAddress, foundPort) }
        }.also { it.start() }
    }

    private fun onPairingWindow(foundHost: String?, foundPort: Int) {
        if (foundHost == null || foundPort <= 0) return
        host = foundHost
        port = foundPort
        askForCode("Open this notification with its arrow and tap Enter code.")
    }

    private fun pair(code: String) {
        show("Connecting", "One moment.")
        val phone = (application as App).phone
        scope.launch {
            val problem = runCatching { phone.pair(host, port, code) }.exceptionOrNull()
            if (problem != null) {
                askForCode("That did not work. Check the code and type it again.")
                return@launch
            }
            phone.connect()
            phone.returnToApp()
            stopSelf()
        }
    }

    private fun askForCode(text: String) {
        val input = RemoteInput.Builder(CODE).setLabel("6-digit code").build()
        val reply = PendingIntent.getService(
            this, 0, Intent(this, PairingService::class.java), PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val action = Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_giko), "Enter code", reply)
            .addRemoteInput(input).build()
        show("Pairing code", text, action)
    }

    private fun show(title: String, text: String, action: Notification.Action? = null) {
        val notification = Notifications.build(this, Notifications.QUESTIONS, title, text).setContentIntent(null).apply { action?.let(::addAction) }.build()
        startForeground(Notifications.PAIRING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    companion object {
        private const val CODE = "code"

        fun start(context: Context) = context.startForegroundService(Intent(context, PairingService::class.java))
    }
}
