package com.sharmadhiraj.giko.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.agent.Agent
import com.sharmadhiraj.giko.agent.Outcome
import com.sharmadhiraj.giko.agent.Question
import com.sharmadhiraj.giko.agent.QuestionKind
import com.sharmadhiraj.giko.agent.TaskState
import com.sharmadhiraj.giko.agent.pickOption
import com.sharmadhiraj.giko.agent.yesOrNo
import com.sharmadhiraj.giko.voice.Voice
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TaskScreen(agent: Agent, voice: Voice, state: TaskState, onStop: () -> Unit) {
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxSize().padding(24.dp), Arrangement.spacedBy(16.dp), Alignment.CenterHorizontally) {
            TaskTitle(state.task)
            if (state.outcome != null) {
                Result(state.outcome, Modifier.weight(1f))
                MainButton("New task") { scope.launch { agent.clear() } }
                SideButton("Open the app") { scope.launch { agent.showApp() } }
            } else {
                if (state.isOnScreen) OnYourScreen(Modifier.weight(1f)) else LivePicture(agent, Modifier.weight(1f))
                if (state.question != null) {
                    QuestionForm(state.question, voice, state.isSpoken, onAnswer = agent::answer)
                } else {
                    Text(
                        state.status, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.isPaused) MainButton("Continue") { scope.launch { agent.showApp() } }
                    SideButton("Stop", onClick = onStop)
                }
            }
        }
    }
}

@Composable
private fun Result(outcome: Outcome, modifier: Modifier) = Column(
    modifier.fillMaxWidth().verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
) {
    if (outcome.isDone) Orb(ORB_SIZE, R.drawable.ic_done) else Orb(ORB_SIZE, R.drawable.ic_question, colors = GLOW_FAILED)
    SelectionContainer { Text(outcome.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) }
}

/** The same question on the task page and in the sheet. [calls] counts how often the person called the agent by name to answer it. */
@Composable
fun QuestionForm(question: Question, voice: Voice, isSpoken: Boolean, calls: Int = 0, onAnswer: (String) -> Unit) = Column(
    Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
) {
    var text by remember(question) { mutableStateOf("") }
    var isTyping by remember(question) { mutableStateOf(false) }
    Text(question.text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    VoiceAnswer(
        voice, question to calls, isHandsFree = calls > 0 || isSpoken && question.kind != QuestionKind.HAND_OVER,
        askAgain = when (question.kind) {
            QuestionKind.TEXT -> "I did not hear an answer. Please say it again."
            QuestionKind.YES_OR_NO -> "Sorry, was that a yes or a no?"
            QuestionKind.HAND_OVER -> "Say done when you are finished."
        },
        expected = when (question.kind) {
            QuestionKind.TEXT -> question.options
            QuestionKind.YES_OR_NO -> listOf("yes", "no", "okay", "cancel")
            QuestionKind.HAND_OVER -> listOf("done", "finished", "ready")
        },
        understand = { guesses ->
            when (question.kind) {
                QuestionKind.TEXT -> pickOption(guesses, question.options) ?: guesses.firstOrNull()
                QuestionKind.YES_OR_NO -> yesOrNo(guesses)
                QuestionKind.HAND_OVER -> yesOrNo(guesses)?.takeIf { it == Agent.YES }
            }
        },
        beforeListening = { if (calls == 0) voice.awaitSaid(question.spoken) }, onAnswer,
    )
    when (question.kind) {
        QuestionKind.YES_OR_NO -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SideButton("No", Modifier.weight(1f)) { onAnswer(Agent.NO) }
            MainButton("Yes", Modifier.weight(1f)) { onAnswer(Agent.YES) }
        }
        QuestionKind.HAND_OVER -> MainButton("I am finished") { onAnswer(Agent.YES) }
        QuestionKind.TEXT -> if (question.options.isNotEmpty() && !isTyping) Options(question.options, onAnswer) { isTyping = true } else {
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth().opensKeyboard(isTyping), shape = MaterialTheme.shapes.medium, label = { Text("Your answer") },
            )
            MainButton("Answer", enabled = text.isNotBlank()) { onAnswer(text) }
        }
    }
}

@Composable
private fun Options(options: List<String>, onAnswer: (String) -> Unit, onOther: () -> Unit) = Column(
    Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally,
) {
    options.forEach { option -> SideButton(option, maxLines = 3) { onAnswer(option) } }
    TextButton(onOther) { Text("Something else") }
}

@Composable
private fun OnYourScreen(modifier: Modifier) = Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Orb(ORB_SIZE, null, isLively = true) }

/** What the hidden screen shows right now, about once a second while this page is open. The frame is there from the start. */
@Composable
private fun LivePicture(agent: Agent, modifier: Modifier) {
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(agent) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                agent.picture()?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { picture = it.asImageBitmap() } }
                delay(PICTURE_EVERY_MILLIS)
            }
        }
    }
    val shape = RoundedCornerShape(28.dp)
    val shown = picture
    val phoneShape = remember(shown == null) { shown?.let { it.width / it.height.toFloat() } ?: USUAL_PHONE_SHAPE }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (maxHeight < SMALLEST_PICTURE) Orb(maxHeight, null, isLively = true) else Box(
            Modifier.fillMaxHeight().aspectRatio(phoneShape, matchHeightConstraintsFirst = true).clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow).border(3.dp, Brush.sweepGradient(GLOW), shape),
            contentAlignment = Alignment.Center,
        ) {
            if (shown == null) Orb(ORB_SIZE, null, isLively = true) else Image(shown, "What the agent sees", Modifier.fillMaxSize())
        }
    }
}

private val ORB_SIZE = 120.dp
private val SMALLEST_PICTURE = 180.dp
private const val USUAL_PHONE_SHAPE = 0.45f
private const val PICTURE_EVERY_MILLIS = 1_000L
