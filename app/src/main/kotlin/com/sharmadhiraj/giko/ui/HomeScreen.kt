package com.sharmadhiraj.giko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.WorkPlace
import com.sharmadhiraj.giko.setup.PhoneState
import com.sharmadhiraj.giko.voice.CALL

private val examples = listOf("What is the weather tomorrow?", "Turn on dark mode", "Find a good pasta recipe", "How big is my free storage?")

@Composable
fun HomeScreen(phone: PhoneState, place: WorkPlace, favourites: List<String>, answersToName: Boolean, onStart: (String) -> Unit, onSpeak: () -> Unit, onReconnect: () -> Unit, onSettings: () -> Unit) {
    var task by rememberSaveable { mutableStateOf("") }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                PhoneStatus(phone, onReconnect)
                Spacer(Modifier.weight(1f))
                IconButton(onSettings) { Icon(painterResource(R.drawable.ic_settings), "Settings", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            SpeakArea(answersToName, onSpeak, Modifier.weight(1f))
            PlaceChoice(place, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                (favourites + examples).distinct().take(MAX_CHIPS).forEach { SuggestionChip({ task = it }, { Text(it) }, shape = CircleShape) }
            }
            TaskField(task, onChange = { task = it }, onStart = { if (task.isNotBlank()) onStart(task.trim()) })
        }
    }
}

@Composable
private fun SpeakArea(answersToName: Boolean, onSpeak: () -> Unit, modifier: Modifier) = BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    val orbSize = minOf(maxHeight * 0.55f, 220.dp)
    val hasRoomForHint = maxHeight >= ROOM_FOR_HINT * LocalDensity.current.fontScale
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (orbSize >= SMALLEST_ORB) {
            Orb(
                orbSize, null,
                Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onSpeak).semantics { contentDescription = "Tap and speak" },
            )
        }
        Text("What should I do?", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        if (hasRoomForHint) Text(
            if (answersToName) "Say \"$CALL\", tap, or type below" else "Tap and speak, or type below", Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TaskField(task: String, onChange: (String) -> Unit, onStart: () -> Unit) = TextField(
    task, onChange, Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 60.dp), shape = MaterialTheme.shapes.large, maxLines = 4,
    placeholder = { Text("Type a task") },
    trailingIcon = {
        FilledIconButton(onStart, Modifier.padding(end = 8.dp).size(44.dp), enabled = task.isNotBlank()) {
            Icon(painterResource(R.drawable.ic_start), "Start")
        }
    },
    colors = TextFieldDefaults.colors(
        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant, unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
    ),
    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions { onStart() },
)

/** Always the same height, so nothing on the page moves when the connection changes. */
@Composable
private fun PhoneStatus(phone: PhoneState, onReconnect: () -> Unit) {
    val (color, text) = when (phone) {
        PhoneState.READY -> Color(0xFF2BC48A) to "Ready"
        PhoneState.CONNECTING -> Color(0xFFFFB03A) to "Connecting"
        else -> MaterialTheme.colorScheme.error to "Not connected. Try again"
    }
    Surface(onReconnect, enabled = phone == PhoneState.NOT_CONNECTED, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

private const val MAX_CHIPS = 6
private val SMALLEST_ORB = 72.dp
private val ROOM_FOR_HINT = 220.dp
