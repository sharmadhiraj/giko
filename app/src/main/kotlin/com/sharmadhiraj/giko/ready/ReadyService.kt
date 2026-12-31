package com.sharmadhiraj.giko.ready

import android.Manifest
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.provider.Settings
import androidx.core.content.edit
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.Notifications
import com.sharmadhiraj.giko.ui.AskActivity
import com.sharmadhiraj.giko.voice.CALL
import com.sharmadhiraj.giko.voice.NameListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps the agent within reach of any app: by the floating button, by its name, or both. */
class ReadyService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val app get() = application as App
    private var button: FloatingButton? = null
    private var listening: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val mayListen = answersToName(this) && checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED && holdMicrophone()
        if (!mayListen) show(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        if (!isWanted(this) || !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (hasButton(this)) showButton() else hideButton()
        if (!mayListen) {
            listening?.cancel()
            listening = null
        } else if (listening == null) {
            listening = scope.launch { NameListener(this@ReadyService) { startActivity(AskActivity.intent(this@ReadyService, isCalled = true)) }.run() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        button?.remove()
    }

    /** Android refuses the microphone to a service that starts by itself, such as after a restart, until the person opens the app. */
    private fun holdMicrophone() = try {
        show(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        true
    } catch (_: SecurityException) {
        false
    }

    private fun show(type: Int) {
        val ways = listOfNotNull("say \"$CALL\"".takeIf { answersToName(this) }, "tap the button at the side of the screen".takeIf { hasButton(this) })
        val text = ways.joinToString(" or ").replaceFirstChar(Char::titlecase) + "."
        startForeground(Notifications.READY_ID, Notifications.build(this, Notifications.PROGRESS, "Ready", text).build(), type)
    }

    private fun showButton() {
        if (button != null) return
        val shown = FloatingButton(this) { startActivity(AskActivity.intent(this)) }.also { button = it }
        scope.launch { app.agent.state.collect(shown::show) }
        scope.launch { app.isOpen.collect(shown::hideWhile) }
        scope.launch { app.agent.touches.collect(shown::stepAside) }
    }

    private fun hideButton() {
        button?.remove()
        button = null
    }

    companion object {
        private const val BUTTON = "wanted"
        private const val NAME = "name"

        fun hasButton(context: Context) = store(context).getBoolean(BUTTON, true)
        fun answersToName(context: Context) = store(context).getBoolean(NAME, false)
        fun setButton(context: Context, isOn: Boolean) = save(context, BUTTON, isOn)
        fun setAnswersToName(context: Context, isOn: Boolean) = save(context, NAME, isOn)

        fun startIfWanted(context: Context) {
            if (isWanted(context) && Settings.canDrawOverlays(context)) context.startForegroundService(Intent(context, ReadyService::class.java))
        }

        private fun save(context: Context, name: String, isOn: Boolean) {
            store(context).edit { putBoolean(name, isOn) }
            if (isWanted(context)) startIfWanted(context) else context.stopService(Intent(context, ReadyService::class.java))
        }

        private fun isWanted(context: Context) = hasButton(context) || answersToName(context)

        private fun store(context: Context) = context.getSharedPreferences("button", Context.MODE_PRIVATE)
    }
}

class StartAtBoot : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = ReadyService.startIfWanted(context)
}
