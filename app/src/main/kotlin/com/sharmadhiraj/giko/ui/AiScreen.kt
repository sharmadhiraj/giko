package com.sharmadhiraj.giko.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sharmadhiraj.giko.ai.AiSettings
import com.sharmadhiraj.giko.ai.Provider
import com.sharmadhiraj.giko.ai.listModels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiScreen(saved: AiSettings, savedFor: (Provider) -> AiSettings, onBack: (() -> Unit)?, onSave: (AiSettings) -> Unit) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var settings by remember { mutableStateOf(saved) }
    var models by remember { mutableStateOf(emptyList<String>()) }
    var isLoading by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }

    fun change(next: AiSettings) {
        settings = next
        models = emptyList()
        problem = ""
    }

    fun loadModels() {
        isLoading = true
        problem = ""
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { listModels(settings) } }
                .onSuccess {
                    val isFirstSetup = onBack == null
                    if (isFirstSetup && settings.model in it) onSave(settings) else models = it
                }.onFailure { problem = it.message.orEmpty() }
            isLoading = false
        }
    }

    if (models.isNotEmpty()) {
        ModelPicker(models, settings.model, onBack = { models = emptyList() }) { onSave(settings.copy(model = it)) }
        return
    }
    val canLoad = settings.url.isNotEmpty() && (settings.key.isNotEmpty() || settings.provider == Provider.OTHER)
    Screen(
        "Choose your AI", isBranded = onBack == null, onBack = onBack,
        bottom = { MainButton(if (isLoading) "Checking the key" else "Next", enabled = canLoad && !isLoading, onClick = ::loadModels) },
    ) {
        Text("It does the thinking, with a key of your own. The key stays encrypted on this phone.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Provider.entries.forEach { provider ->
                FilterChip(settings.provider == provider, { change(savedFor(provider)) }, label = { Text(provider.title) })
            }
        }
        if (settings.provider == Provider.OTHER) {
            OutlinedTextField(
                settings.baseUrl, { change(settings.copy(baseUrl = it)) }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
                label = { Text("Address") }, supportingText = { Text("Any OpenAI-compatible server, for example http://192.168.1.10:11434/v1") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )
        }
        OutlinedTextField(
            settings.key, { change(settings.copy(key = it.trim())) }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
            label = { Text(if (settings.provider == Provider.OTHER) "API key (if needed)" else "API key") },
            trailingIcon = {
                if (settings.key.isEmpty()) TextButton({
                    scope.launch {
                        val key = clipboard.pastedText()
                        if (key == null) problem = "Nothing is copied yet." else change(settings.copy(key = key))
                    }
                }) { Text("Paste") }
            },
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (problem.isNotEmpty()) Text(problem, color = MaterialTheme.colorScheme.error)
        KeyGuide(settings.provider)
    }
}

@Composable
private fun KeyGuide(provider: Provider) = Surface(Modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surfaceContainerLow) {
    val links = LocalUriHandler.current
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp)) {
        if (provider.keyPage.isNotEmpty()) {
            Text("How to get a key", style = MaterialTheme.typography.titleMedium)
            Text("1. Open the key page and sign in.\n2. Create a key and copy it.\n3. Come back and paste it above.")
        }
        Text(provider.cost, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (provider.keyPage.isNotEmpty()) SideButton("Open the key page") { links.openUri(provider.keyPage) }
    }
}

private suspend fun Clipboard.pastedText(): String? =
    getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()?.ifEmpty { null }

@Composable
private fun ModelPicker(models: List<String>, current: String, onBack: () -> Unit, onPick: (String) -> Unit) {
    var filter by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)
    Screen("Choose a model", onBack = onBack) {
        Text("Smaller models are faster and cheaper.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (models.size > SHORT_LIST) {
            OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium, label = { Text("Search models") })
        }
        Column {
            models.filter { filter.trim().lowercase() in it.lowercase() }.take(MAX_SHOWN).forEach { model ->
                Text(
                    model, Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(model) }.padding(vertical = 14.dp),
                    color = if (model == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private const val SHORT_LIST = 12
private const val MAX_SHOWN = 60
