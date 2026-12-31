package com.sharmadhiraj.giko.agent

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import android.widget.Toast
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.Notifications
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.ui.AskActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps a task running while the person uses other apps or the screen is off, and asks its questions as notifications. */
class AgentService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val agent get() = (application as App).agent
    private val notifications by lazy { getSystemService(NotificationManager::class.java) }
    private var work: Job? = null
    private var shownQuestion: Question? = null
    private var lastStart = 0

    /** A task on the person's screen also keeps that screen on. */
    @Suppress("DEPRECATION")
    private val awake by lazy {
        val level = if (agent.state.value.isOnScreen) PowerManager.SCREEN_DIM_WAKE_LOCK else PowerManager.PARTIAL_WAKE_LOCK
        getSystemService(PowerManager::class.java).newWakeLock(level, "giko:task").apply { setReferenceCounted(false) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStart = startId
        when (intent?.action) {
            START -> start()
            STOP -> {
                agent.stopWaiting()
                work?.cancel() ?: stopSelf(startId)
            }
            ANSWER -> answer(intent)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        notifications.cancel(Notifications.QUESTION_ID)
        if (awake.isHeld) awake.release()
    }

    private fun start() {
        showProgress(agent.state.value)
        if (work != null) return
        notifications.cancel(Notifications.RESULT_ID)
        awake.acquire(MAX_TASK_MILLIS)
        val watcher = scope.launch { agent.state.collect(::show) }
        work = scope.launch { agent.run((application as App).aiSettings.load()) }.also { job ->
            job.invokeOnCompletion {
                work = null
                watcher.cancel()
                stopForeground(STOP_FOREGROUND_REMOVE)
                val isSeen = (application as App).isOpen.value
                agent.state.value.outcome?.takeUnless { isSeen }?.let { if (agent.state.value.isOnScreen || !notifications.areNotificationsEnabled()) openSheet() else showOutcome(it) }
                stopSelf(lastStart)
            }
        }
    }

    private fun answer(intent: Intent) {
        val typed = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(ANSWER)?.toString()
        agent.answer(typed ?: intent.getStringExtra(ANSWER) ?: return)
    }

    private fun show(state: TaskState) {
        showProgress(state)
        val question = state.question
        if (question === shownQuestion) return
        shownQuestion = question
        notifications.cancel(Notifications.QUESTION_ID)
        if (question != null) showQuestion(question)
    }

    /** Without notifications the sheet is the only way to reach the person. */
    private val hasAttention get() = agent.state.value.let { it.isOnScreen || it.isSpoken } || !notifications.areNotificationsEnabled()

    /** Over the app the person is in. Not for a hand-over, where they need that app themselves. */
    private fun openSheet() {
        if (!(application as App).isOpen.value) startActivity(AskActivity.intent(this))
    }

    private fun showProgress(state: TaskState) {
        val notification = Notifications.build(this, Notifications.PROGRESS, state.task.take(60), state.activity.ifEmpty { "Starting" })
            .addAction(action("Stop", command(this, STOP, 1))).build()
        startForeground(Notifications.TASK_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    }

    private fun showQuestion(question: Question) {
        val title = if (question.kind == QuestionKind.HAND_OVER) "Your turn" else "Giko asks"
        val notification = Notifications.build(this, Notifications.QUESTIONS, title, question.text)
        when (question.kind) {
            QuestionKind.YES_OR_NO -> {
                notification.addAction(action("Yes", answerCommand(Agent.YES, 2)))
                notification.addAction(action("No", answerCommand(Agent.NO, 3)))
            }
            QuestionKind.HAND_OVER -> notification.addAction(action("Done", answerCommand(Agent.YES, 4)))
            QuestionKind.TEXT -> {
                question.options.takeIf { it.size <= MAX_ACTIONS }?.forEachIndexed { index, option -> notification.addAction(action(option, answerCommand(option, FIRST_OPTION + index))) }
                val input = RemoteInput.Builder(ANSWER).setLabel("Your answer").build()
                val reply = PendingIntent.getService(
                    this, 5, Intent(this, AgentService::class.java).setAction(ANSWER),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                notification.addAction(Notification.Action.Builder(icon, "Answer", reply).addRemoteInput(input).build())
            }
        }
        notifications.notify(Notifications.QUESTION_ID, notification.build())
        if (question.kind == QuestionKind.HAND_OVER) Toast.makeText(this, "Your turn: ${question.text}", Toast.LENGTH_LONG).show()
        else if (hasAttention) openSheet()
    }

    private fun showOutcome(outcome: Outcome) {
        val title = if (outcome.isDone) "Done" else "Not done"
        notifications.notify(
            Notifications.RESULT_ID, Notifications.build(this, Notifications.QUESTIONS, title, outcome.text).setOngoing(false).setAutoCancel(true).build(),
        )
    }

    private val icon get() = Icon.createWithResource(this, R.drawable.ic_giko)

    private fun action(title: String, intent: PendingIntent) = Notification.Action.Builder(icon, title, intent).build()

    private fun answerCommand(text: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, AgentService::class.java).setAction(ANSWER).putExtra(ANSWER, text),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val START = "start"
        private const val STOP = "stop"
        private const val ANSWER = "answer"
        private const val MAX_ACTIONS = 2
        private const val FIRST_OPTION = 10
        private const val MAX_TASK_MILLIS = 60 * 60_000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, AgentService::class.java).setAction(START))
        }

        /** Android refuses this only when the app is in the background without a running task, so there is nothing to stop. */
        fun stop(context: Context) {
            try {
                context.startService(Intent(context, AgentService::class.java).setAction(STOP))
            } catch (_: IllegalStateException) {
                Log.i("Giko", "No task to stop")
            }
        }

        private fun command(context: Context, action: String, code: Int) = PendingIntent.getService(
            context, code, Intent(context, AgentService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
