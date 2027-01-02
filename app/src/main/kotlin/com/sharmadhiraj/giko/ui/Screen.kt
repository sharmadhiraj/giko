package com.sharmadhiraj.giko.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharmadhiraj.giko.R

/** Every page has the same shape: a title, content that scrolls, and the main action always at the bottom. The setup pages show who is asking ([isBranded]). */
@Composable
fun Screen(
    title: String, note: String? = null, isBranded: Boolean = false, onBack: (() -> Unit)? = null, bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxSize().padding(horizontal = 24.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = if (onBack == null) 32.dp else 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            onBack?.let { BackButton(it) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isBranded) Orb(72.dp, null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    note?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
                    Text(title, Modifier.semantics { heading() }, style = if (isBranded) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge)
                }
            }
            content()
        }
        bottom?.let { Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = it) }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) = Row(Modifier.fillMaxWidth()) {
    IconButton(onBack, Modifier.padding(start = 0.dp)) { Icon(painterResource(R.drawable.ic_back), "Back", tint = MaterialTheme.colorScheme.onSurface) }
}

@Composable
fun MainButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, onClick: () -> Unit) =
    Button(
        onClick, modifier.heightIn(min = 56.dp).then(if (enabled) Modifier.background(Brush.horizontalGradient(BUTTON_GLOW), ButtonDefaults.shape) else Modifier),
        enabled = enabled, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White),
    ) { Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium) }

@Composable
fun SideButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), maxLines: Int = 1, onClick: () -> Unit) =
    OutlinedButton(onClick, modifier.heightIn(min = 56.dp)) {
        Text(text, maxLines = maxLines, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    }

/** The whole task, in smaller letters when it is long. A very long one opens with a tap and then scrolls. */
@Composable
fun TaskTitle(task: String, style: TextStyle = MaterialTheme.typography.titleLarge, color: Color = Color.Unspecified) {
    var isOpen by remember(task) { mutableStateOf(false) }
    var isCut by remember(task) { mutableStateOf(false) }
    val fitting = when {
        task.length <= SHORT_TASK -> style
        task.length <= LONG_TASK -> MaterialTheme.typography.titleMedium
        else -> MaterialTheme.typography.bodyMedium
    }
    val whole = if (isOpen) Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()) else Modifier
    Text(
        task, (if (isCut) Modifier.clickable(onClickLabel = if (isOpen) "Show less" else "Show the whole task") { isOpen = !isOpen } else Modifier).then(whole),
        color, maxLines = if (isOpen) Int.MAX_VALUE else TITLE_LINES, overflow = TextOverflow.Ellipsis, style = fitting, textAlign = TextAlign.Center,
        onTextLayout = { if (!isOpen) isCut = it.hasVisualOverflow },
    )
}

private const val SHORT_TASK = 50
private const val LONG_TASK = 110
private const val TITLE_LINES = 4
val MAX_WIDTH = 560.dp
