package com.sharmadhiraj.giko.ui

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.MainActivity
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.agent.Agent
import com.sharmadhiraj.giko.agent.AgentService
import com.sharmadhiraj.giko.agent.TaskState
import com.sharmadhiraj.giko.agent.yesOrNo
import com.sharmadhiraj.giko.setup.PhoneState
import com.sharmadhiraj.giko.voice.rememberEar
import kotlinx.coroutines.launch

/** A small sheet over whatever the person is doing: say or type a task, answer a question, read the result. */
class AskActivity : ComponentActivity() {
    private var calls by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        noteCall(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        if (app.phone.state.value in setOf(PhoneState.NOT_PAIRED, PhoneState.RESTRICTED) || !app.aiSettings.load().isComplete) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        noteCall(intent)
        enableEdgeToEdge()
        setContent { AppTheme { Sheet(app, calls, ::finish) } }
    }

    /** Called by name with the screen off: wakes the phone, but never past a real lock. */
    private fun noteCall(intent: Intent) {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (!intent.getBooleanExtra(IS_CALLED, false) || keyguard.isDeviceLocked) return
        calls++
        setTurnScreenOn(true)
        if (keyguard.isKeyguardLocked) keyguard.requestDismissKeyguard(this, null)
    }

    companion object {
        private const val IS_CALLED = "isCalled"

        /** [isCalled]: the person said the name, and may not have a hand free. */
        fun intent(context: Context, isCalled: Boolean = false): Intent =
            Intent(context, AskActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(IS_CALLED, isCalled)
    }
}

@Composable
private fun Sheet(app: App, calls: Int, onClose: () -> Unit) {
    val current by app.agent.state.collectAsStateWithLifecycle()
    var last by remember { mutableStateOf<TaskState?>(null) }
    val task = last ?: current
    /** Keeps what it shows while it closes, instead of listening for a new task. */
    val close = {
        last = task
        onClose()
    }
    LaunchedEffect(calls) {
        if (calls == 0) return@LaunchedEffect
        last = null
        app.voice.stop()
        if (current.outcome != null) app.agent.clear()
    }
    val outside = remember { MutableInteractionSource() }
    var hadQuestion by remember { mutableStateOf(false) }
    LaunchedEffect(task.question) {
        val isAnsweredElsewhere = hadQuestion && task.question == null && task.isRunning
        hadQuestion = task.question != null
        if (isAnsweredElsewhere) close()
    }
    Box(
        Modifier.fillMaxSize().ignoreKeys().clickable(outside, indication = null, onClick = close).safeDrawingPadding().imePadding().padding(12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        ElevatedCard(Modifier.widthIn(max = MAX_WIDTH).fillMaxWidth().ignoreKeys().clickable(outside, indication = null) {}) {
            Column(
                Modifier.padding(20.dp).heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
            ) {
                if (task.task.isEmpty()) {
                    AskForTask(app, calls, close) { words, isSpoken ->
                        close()
                        app.startTask(words, isSpoken)
                    }
                } else {
                    CurrentTask(app, task, calls, close)
                }
            }
        }
    }
}

@Composable
private fun AskForTask(app: App, calls: Int, onClose: () -> Unit, onStart: (String, Boolean) -> Unit) {
    var text by remember { mutableStateOf("") }
    var isTyping by remember { mutableStateOf(false) }
    var opensKeyboard by remember { mutableStateOf(false) }
    val ear = rememberEar { guesses, problem ->
        val words = guesses.firstOrNull()
        when {
            words != null -> onStart(words, true)
            calls > 0 -> {
                onClose()
                problem?.let(app::sayAloud)
            }
            else -> isTyping = true
        }
    }
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) ear.listen() else isTyping = true }
    LaunchedEffect(ear, calls) {
        app.voice.warmUp()
        when {
            !ear.canListen -> isTyping = true
            ear.isAllowed -> ear.listen()
            else -> askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (isTyping) {
        Text("What should I do?", style = MaterialTheme.typography.titleLarge)
        ear.problem?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth().opensKeyboard(opensKeyboard), shape = MaterialTheme.shapes.medium, label = { Text("Your task") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions { if (text.isNotBlank()) onStart(text.trim(), false) },
        )
        PlaceChoice(app.workPlace)
        MainButton("Start", enabled = text.isNotBlank()) { onStart(text.trim(), false) }
    } else {
        Orb(ORB_SIZE, R.drawable.ic_mic, isLively = ear.isListening)
        Text(ear.words.ifEmpty { "I am listening" }, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        PlaceChoice(app.workPlace)
        TextButton({
            text = ear.words
            ear.close()
            opensKeyboard = true
            isTyping = true
        }) { Text("Type instead") }
    }
}

@Composable
private fun CurrentTask(app: App, state: TaskState, calls: Int, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val outcome = state.outcome
    TaskTitle(state.task, MaterialTheme.typography.bodyLarge, MaterialTheme.colorScheme.onSurfaceVariant)
    when {
        outcome != null -> {
            Orb(ORB_SIZE, if (outcome.isDone) R.drawable.ic_done else R.drawable.ic_question, colors = if (outcome.isDone) GLOW else GLOW_FAILED)
            Text(outcome.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SideButton("Open the app", Modifier.weight(1f)) {
                    scope.launch {
                        app.agent.showApp()
                        onClose()
                    }
                }
                MainButton("OK", Modifier.weight(1f)) {
                    onClose()
                    app.closeTask()
                }
            }
        }
        state.question != null -> {
            val answer: (String) -> Unit = {
                app.agent.answer(it)
                onClose()
            }
            QuestionForm(state.question, app.voice, state.isSpoken, calls, answer)
        }
        else -> {
            Orb(ORB_SIZE, null, isLively = true)
            Text(state.status, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            if (calls > 0) VoiceAnswer(
                app.voice, calls, isHandsFree = true, askAgain = "I am still working. Say stop, or continue.", expected = listOf("stop", "continue", "cancel"), understand = ::yesOrNo, beforeListening = {},
            ) { answer ->
                if (answer == Agent.NO) AgentService.stop(context)
                onClose()
            }
            SideButton("Stop") { AgentService.stop(context) }
        }
    }
}

/** Otherwise a space typed on a real keyboard counts as a tap here. */
private fun Modifier.ignoreKeys() = focusProperties { canFocus = false }

private val ORB_SIZE = 104.dp
