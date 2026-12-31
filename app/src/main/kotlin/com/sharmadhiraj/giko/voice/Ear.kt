package com.sharmadhiraj.giko.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Listens for one sentence at a time, for a page that shows the words as they come in. */
class Ear(private val context: Context, private val onEnd: (String?) -> Unit) {
    var words by mutableStateOf("")
        private set
    var isListening by mutableStateOf(false)
        private set
    private var speech: Speech? = null

    val canListen: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)
    val isAllowed: Boolean get() = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun listen() {
        close()
        Microphone.take(this)
        words = ""
        isListening = true
        speech = Speech(context, onWords = { words = it }) {
            close()
            onEnd(it)
        }.also(Speech::start)
    }

    fun close() {
        isListening = false
        speech?.close()
        speech = null
        Microphone.giveBack(this)
    }
}

@Composable
fun rememberEar(onEnd: (String?) -> Unit): Ear {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onEnd)
    val ear = remember { Ear(context) { latest(it) } }
    DisposableEffect(ear) { onDispose(ear::close) }
    return ear
}
