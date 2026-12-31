package com.sharmadhiraj.giko.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Listens once with the phone's own speech recognition. [expected] helps it with short answers, which it easily mishears. */
class Speech(
    context: Context, private val expected: List<String>, private val onWords: (String) -> Unit,
    private val onEnd: (guesses: List<String>, problem: String?) -> Unit,
) : RecognitionListener {
    private val recognizer = SpeechRecognizer.createSpeechRecognizer(context).also { it.setRecognitionListener(this) }

    fun start() = recognizer.startListening(
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                if (expected.isEmpty()) RecognizerIntent.LANGUAGE_MODEL_FREE_FORM else RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH,
            )
            .putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(expected))
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
    )

    fun close() = recognizer.destroy()

    override fun onPartialResults(partialResults: Bundle?) {
        partialResults.guesses().firstOrNull()?.let(onWords)
    }

    override fun onResults(results: Bundle?) = onEnd(results.guesses(), null)

    override fun onError(error: Int) = onEnd(
        emptyList(),
        when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                "Speech recognition needs the internet right now."
            SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Another app is using the microphone."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Speech recognition does not have this phone's language yet."
            else -> "Speech recognition did not work."
        },
    )

    private fun Bundle?.guesses() = this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter(String::isNotBlank)

    override fun onReadyForSpeech(params: Bundle?) = Unit
    override fun onBeginningOfSpeech() = Unit
    override fun onRmsChanged(rmsdB: Float) = Unit
    override fun onBufferReceived(buffer: ByteArray?) = Unit
    override fun onEndOfSpeech() = Unit
    override fun onEvent(eventType: Int, params: Bundle?) = Unit
}
