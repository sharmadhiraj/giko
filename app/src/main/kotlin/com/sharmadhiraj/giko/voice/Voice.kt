package com.sharmadhiraj.giko.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.textclassifier.TextClassificationManager
import android.view.textclassifier.TextLanguage
import com.sharmadhiraj.giko.agent.QuestionKind
import com.sharmadhiraj.giko.agent.TaskState
import com.sharmadhiraj.giko.ready.ReadyService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Reads a task aloud when the person gave it by voice: the main steps, the questions and the result. */
class Voice(private val context: Context) : UtteranceProgressListener() {
    private val isReady = CompletableDeferred<Boolean>()
    private val engine by lazy { TextToSpeech(context) { status -> isReady.complete(status == TextToSpeech.SUCCESS) }.also { it.setOnUtteranceProgressListener(this) } }
    private var current = CompletableDeferred<Unit>()
    private val lastSaid = MutableStateFlow("")
    val said: StateFlow<String> get() = lastSaid

    fun follow(tasks: Flow<TaskState>, scope: CoroutineScope) {
        scope.launch { tasks.map { it.toSay() }.distinctUntilChanged().conflate().collect { if (it.isNotEmpty()) say(it) } }
        scope.launch { tasks.map { it.task.isEmpty() }.distinctUntilChanged().collect { isOver -> if (isOver) stop() } }
    }

    /** The speech engine takes a few seconds to start. */
    fun warmUp() {
        engine
    }

    /** So the microphone does not hear the question itself. */
    suspend fun awaitSaid(text: String) {
        withTimeoutOrNull(MAX_SPEECH_MILLIS) { said.first { it == text } }
    }

    fun stop() {
        if (isReady.isCompleted) engine.stop()
        current.complete(Unit)
    }

    suspend fun say(text: String) {
        warmUp()
        if (withTimeoutOrNull(START_MILLIS) { isReady.await() } == true) {
            engine.language = languageOf(text)
            current = CompletableDeferred()
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), text.hashCode().toString())
            withTimeoutOrNull(MAX_SPEECH_MILLIS) { current.await() }
        }
        lastSaid.value = text
    }

    private suspend fun languageOf(text: String): Locale {
        val usual = Locale.getDefault()
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val languages = context.getSystemService(TextClassificationManager::class.java).textClassifier
                    .detectLanguage(TextLanguage.Request.Builder(text).build())
                languages.getLocale(0).takeIf { languages.getConfidenceScore(it) >= SURE }?.toLocale()
            }.getOrNull()
        }
        val isOther = found != null && found.language != usual.language && engine.isLanguageAvailable(found) >= TextToSpeech.LANG_AVAILABLE
        return if (isOther) found else usual
    }

    private fun TaskState.toSay(): String = when {
        !isSpoken -> ""
        outcome != null -> outcome.text
        question != null -> if (question.kind == QuestionKind.HAND_OVER) "Your turn. ${question.text}${if (ReadyService.answersToName(context)) " Then call me and say done." else ""}" else question.spoken
        else -> news
    }

    override fun onStart(utteranceId: String?) = Unit

    override fun onDone(utteranceId: String?) {
        current.complete(Unit)
    }

    @Deprecated("Deprecated in Java")
    override fun onError(utteranceId: String?) {
        current.complete(Unit)
    }

    private companion object {
        const val START_MILLIS = 5_000L
        const val MAX_SPEECH_MILLIS = 60_000L
        const val SURE = 0.8f
    }
}
