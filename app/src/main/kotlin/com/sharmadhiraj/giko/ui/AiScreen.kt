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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    val links = LocalUriHandler.current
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
        "Choose your AI", onBack = onBack,
        bottom = { MainButton(if (isLoading) "Checking the key" else "Next", enabled = canLoad && !isLoading, onClick = ::loadModels) },
    ) {
        Text("Bring your own key. It stays encrypted on this phone.", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (settings.provider.keyPage.isNotEmpty()) TextButton({ links.openUri(settings.provider.keyPage) }) { Text("Get a key") }
        if (problem.isNotEmpty()) Text(problem, color = MaterialTheme.colorScheme.error)
    }
}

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
