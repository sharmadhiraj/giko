package com.sharmadhiraj.giko.ready

import android.app.AlertDialog
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.WindowManager
import androidx.core.content.edit
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.Notifications
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.ui.AskActivity
import com.sharmadhiraj.giko.voice.CALL
import com.sharmadhiraj.giko.voice.NameListener
import kotlinx.coroutines.CancellationException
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
    private var closeQuestion: AlertDialog? = null
    private var listening: Job? = null
    private var canListen = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        scope.launch { app.isOpen.collect { isOpen -> if (isOpen && answersToName(this@ReadyService) && listening == null) arrange() } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        arrange()
        if (isWanted(this) && Settings.canDrawOverlays(this)) return START_STICKY
        stopSelf()
        return START_NOT_STICKY
    }

    private fun arrange() {
        val mayListen = answersToName(this) && canListen && holdMicrophone()
        if (!mayListen) show(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, isListening = false)
        if (hasButton(this) && Settings.canDrawOverlays(this)) showButton() else hideButton()
        if (!mayListen) {
            listening?.cancel()
            listening = null
        } else if (listening == null) {
            listening = scope.launch { listenForName() }
        }
    }

    private suspend fun listenForName() {
        try {
            NameListener(this) { startActivity(AskActivity.intent(this, isCalled = true)) }.run()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Log.w("Giko", "Cannot listen for the name", error)
            canListen = false
            arrange()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        button?.returnToSide()
    }

    override fun onDestroy() {
        scope.cancel()
        closeQuestion?.dismiss()
        button?.remove()
    }

    /** Android refuses the microphone to a service that starts by itself, such as after a restart, until the person opens the app. */
    private fun holdMicrophone() = try {
        show(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE, isListening = true)
        true
    } catch (_: SecurityException) {
        false
    } catch (_: IllegalStateException) {
        false
    }

    private fun show(type: Int, isListening: Boolean) {
        val ways = listOfNotNull("say \"$CALL\"".takeIf { isListening }, "tap the button at the side of the screen".takeIf { hasButton(this) })
        val hint = when {
            isListening || !answersToName(this) -> null
            canListen -> "Open Giko once, then it listens for its name again."
            else -> "This phone cannot listen for the name."
        }
        val text = listOfNotNull(ways.joinToString(" or ").replaceFirstChar(Char::titlecase).takeIf(String::isNotEmpty)?.plus("."), hint).joinToString(" ")
        startForeground(Notifications.READY_ID, Notifications.build(this, Notifications.PROGRESS, "Ready", text).build(), type)
    }

    private fun showButton() {
        if (button != null) return
        val shown = FloatingButton(this, onTap = { startActivity(AskActivity.intent(this)) }, onClose = ::askToClose).also { button = it }
        scope.launch { app.agent.state.collect(shown::show) }
        scope.launch { app.isOpen.collect(shown::hideWhile) }
        scope.launch { app.agent.touches.collect(shown::stepAside) }
    }

    /** Over the app the person is in, so that they stay there. */
    private fun askToClose() {
        closeQuestion?.dismiss()
        val message = if (answersToName(this)) "The button goes away and \"$CALL\" stops working. You can turn both on again in Giko's settings."
        else "The button goes away. You can turn it on again in Giko's settings."
        closeQuestion = AlertDialog.Builder(ContextThemeWrapper(this, R.style.AppTheme)).setTitle("Close Giko?").setMessage(message)
            .setPositiveButton("Close") { _, _ -> close(this) }.setNegativeButton("Cancel", null).create().apply {
                window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                show()
            }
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

        /** Android may refuse this in the background, such as after a force stop. Then it starts when the person opens the app. */
        fun startIfWanted(context: Context) {
            if (!isWanted(context) || !Settings.canDrawOverlays(context)) return
            try {
                context.startForegroundService(Intent(context, ReadyService::class.java))
            } catch (error: IllegalStateException) {
                Log.i("Giko", "The button starts later", error)
            }
        }

        /** Until the person turns the button or the name on again in the settings. A running task goes on. */
        private fun close(context: Context) {
            store(context).edit { putBoolean(BUTTON, false).putBoolean(NAME, false) }
            rest(context)
        }

        /** Until [startIfWanted]. Giko can do nothing during the setup, and a second notification hides the field for the code. */
        fun rest(context: Context) {
            context.stopService(Intent(context, ReadyService::class.java))
        }

        private fun save(context: Context, name: String, isOn: Boolean) {
            store(context).edit { putBoolean(name, isOn) }
            if (isWanted(context)) startIfWanted(context) else rest(context)
        }

        private fun isWanted(context: Context) = hasButton(context) || answersToName(context)

        private fun store(context: Context) = context.getSharedPreferences("button", Context.MODE_PRIVATE)
    }
}

class StartAtBoot : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = ReadyService.startIfWanted(context)
}
