package com.sharmadhiraj.giko.ui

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sharmadhiraj.giko.R

/** Every page has the same shape: a title, content that scrolls, and the main action always at the bottom. */
@Composable
fun Screen(
    title: String, note: String? = null, onBack: (() -> Unit)? = null, bottom: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = MAX_WIDTH).fillMaxSize().padding(horizontal = 24.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = if (onBack == null) 32.dp else 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            onBack?.let { BackButton(it) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                note?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge) }
                Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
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
    Button(onClick, modifier.heightIn(min = 56.dp), enabled = enabled) { Text(text, style = MaterialTheme.typography.titleMedium) }

@Composable
fun SideButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) =
    OutlinedButton(onClick, modifier.heightIn(min = 56.dp)) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
    }

val MAX_WIDTH = 560.dp
