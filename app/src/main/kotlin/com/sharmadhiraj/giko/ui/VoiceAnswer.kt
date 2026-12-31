package com.sharmadhiraj.giko.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.voice.Voice
import com.sharmadhiraj.giko.voice.rememberEar

/**
 * Takes an answer by voice, beside the buttons. Hands-free it listens by itself and asks again when the answer was unclear,
 * otherwise after a tap on the microphone. [understand] gives null for words that are no answer.
 */
@Composable
fun VoiceAnswer(
    voice: Voice, turn: Any, isHandsFree: Boolean, askAgain: String, expected: List<String>, understand: (guesses: List<String>) -> String?,
    beforeListening: suspend () -> Unit, onAnswer: (String) -> Unit,
) {
    var misses by remember(turn) { mutableIntStateOf(0) }
    val ear = rememberEar { guesses, _ -> understand(guesses)?.let(onAnswer) ?: misses++ }
    if (!ear.canListen) return
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) ear.listen(expected) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(turn, isHandsFree, misses) {
        if (!isHandsFree || !ear.isAllowed || ear.problem != null || misses >= MOST_TRIES) return@LaunchedEffect
        if (misses == 0) beforeListening() else voice.say(askAgain)
        lifecycle.withResumed { ear.listen(expected) }
    }
    Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        if (ear.isListening) {
            Text(ear.words.ifEmpty { "I am listening" }, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center)
        } else {
            TextButton({ if (ear.isAllowed) ear.listen(expected) else askForMicrophone.launch(Manifest.permission.RECORD_AUDIO) }) {
                Icon(painterResource(R.drawable.ic_mic), null)
                Text(ear.problem ?: "Answer by voice", Modifier.padding(start = 8.dp))
            }
        }
    }
}

private const val MOST_TRIES = 3
