package com.sharmadhiraj.giko.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.sharmadhiraj.giko.BuildConfig

/** Listens for one sentence at a time, for a page that shows the words as they come in. */
class Ear(private val context: Context, private val onEnd: (guesses: List<String>, problem: String?) -> Unit) {
    var words by mutableStateOf("")
        private set
    var isListening by mutableStateOf(false)
        private set

    /** Why nothing could be heard, or null when the person just said nothing. */
    var problem by mutableStateOf<String?>(null)
        private set
    private var speech: Speech? = null

    val canListen: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)
    val isAllowed: Boolean get() = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun listen(expected: List<String> = emptyList()) {
        close()
        Microphone.take(this)
        words = ""
        problem = null
        isListening = true
        speech = Speech(context, expected, onWords = { words = it }) { heard, trouble ->
            if (BuildConfig.DEBUG) Log.d("GikoTest", "EAR $heard after \"$words\", problem $trouble")
            close()
            problem = trouble
            onEnd(heard, trouble)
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
fun rememberEar(onEnd: (guesses: List<String>, problem: String?) -> Unit): Ear {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onEnd)
    val ear = remember { Ear(context) { guesses, problem -> latest(guesses, problem) } }
    DisposableEffect(ear) { onDispose(ear::close) }
    return ear
}
