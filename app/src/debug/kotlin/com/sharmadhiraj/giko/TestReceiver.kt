package com.sharmadhiraj.giko

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import com.sharmadhiraj.giko.agent.AgentService
import com.sharmadhiraj.giko.agent.TaskState
import com.sharmadhiraj.giko.ai.AiSettings
import com.sharmadhiraj.giko.ai.Provider
import com.sharmadhiraj.giko.ui.AskActivity
import com.sharmadhiraj.giko.voice.NameSpotter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Lets tools/agent_test.py run tasks without touching the screen, and follow them in the log. */
class TestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as App
        if (watcher == null) {
            watcher = scope.launch { app.agent.state.collect(::report) }
            scope.launch { app.voice.said.collect { if (it.isNotEmpty()) Log.i("GikoTest", "SAID $it") } }
        }
        intent.getStringExtra("screen")?.let { app.workPlace.choose(it == "on") }
        saveAi(app, intent)
        when (intent.getStringExtra("do")) {
            "start" -> app.startTask(intent.getStringExtra("task").orEmpty(), isSpoken = intent.getStringExtra("spoken") == "on")
            "answer" -> app.agent.answer(intent.getStringExtra("text").orEmpty())
            "stop" -> AgentService.stop(context)
            "clear" -> app.closeTask()
            "forget" -> app.lessons.forget()
            "call" -> context.startActivity(AskActivity.intent(context, isCalled = true))
            "hear" -> scope.launch(Dispatchers.Default) { hear(context) }
            "show" -> scope.launch { app.agent.showApp() }
        }
    }

    /** Plays the sounds in files/calls to the name spotter, instead of the microphone. */
    private fun hear(context: Context) = NameSpotter(context).use { spotter ->
        context.filesDir.resolve("calls").listFiles().orEmpty().sorted().forEach { file ->
            val bytes = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val sound = FloatArray(bytes.remaining()) { bytes.get(it) / 32768f } + FloatArray(NameSpotter.SAMPLE_RATE)
            val start = SystemClock.elapsedRealtime()
            val isHeard = sound.toList().chunked(1_600).map { spotter.hears(it.toFloatArray()) }.any { it }
            Log.i("GikoTest", "HEARD ${file.name} $isHeard ${sound.size / 16} ms of sound in ${SystemClock.elapsedRealtime() - start} ms")
        }
        Log.i("GikoTest", "HEARD all")
    }

    private fun saveAi(app: App, intent: Intent) {
        val provider = intent.getStringExtra("provider")?.let(Provider::valueOf)
        val saved = provider?.let(app.aiSettings::load) ?: app.aiSettings.load()
        val url = intent.getStringExtra("url")
        val key = intent.getStringExtra("key")
        val model = intent.getStringExtra("model")
        if (listOfNotNull(provider, url, key, model).isEmpty()) return
        app.aiSettings.save(AiSettings(provider ?: saved.provider, url ?: saved.baseUrl, key ?: saved.key, model ?: saved.model))
    }

    private fun report(state: TaskState) {
        val text = when {
            state.outcome != null -> "OUTCOME ${if (state.outcome.isDone) "done" else "failed"}: ${state.outcome.text}"
            state.question != null -> "QUESTION ${state.question.kind}: ${state.question.text}"
            state.isPaused -> "PAUSED"
            else -> state.activity
        }
        Log.i("GikoTest", text.replace('\n', ' '))
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        var watcher: Job? = null
    }
}
