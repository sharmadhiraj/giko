package com.sharmadhiraj.giko.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.BuildConfig
import com.sharmadhiraj.giko.ai.AiSettings
import com.sharmadhiraj.giko.ready.ReadyService
import com.sharmadhiraj.giko.voice.CALL

@Composable
fun SettingsScreen(app: App, ai: AiSettings, onEditAi: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    var hasButton by rememberSaveable { mutableStateOf(ReadyService.hasButton(context)) }
    var answersToName by rememberSaveable { mutableStateOf(ReadyService.answersToName(context)) }
    LifecycleResumeEffect(Unit) {
        hasButton = ReadyService.hasButton(context) // may be closed by now, over another app
        answersToName = ReadyService.answersToName(context)
        onPauseOrDispose { }
    }
    val setAnswersToName = { isOn: Boolean ->
        answersToName = isOn
        ReadyService.setAnswersToName(context, isOn)
    }
    var isRefused by rememberSaveable { mutableStateOf(false) }
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        if (isAllowed) setAnswersToName(true) else if (isRefused) context.openAppSettings()
        isRefused = !isAllowed
    }
    val canHear = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    var isLearning by remember { mutableStateOf(app.isLearning) }
    var learned by remember { mutableIntStateOf(app.lessons.size) }
    BackHandler(onBack = onBack)
    Screen("Settings", onBack = onBack) {
        SettingRow("AI", "${ai.provider.title}, ${ai.model}", onClick = onEditAi)
        SwitchRow("Show Giko everywhere", "A small button on top of every app. Tap it to ask, or drag it to the bottom to close it.", hasButton) {
            hasButton = it
            ReadyService.setButton(context, it)
        }
        SwitchRow("Answer to \"$CALL\"", when {
            !canHear -> "This phone has no speech recognition. Install one, such as the Google app."
            isRefused -> "Allow the microphone first. Tap to open the phone's settings for Giko."
            else -> "Hands-free while the phone is unlocked. The microphone stays on, and needs more battery."
        }, answersToName && canHear, isEnabled = canHear) { isOn ->
            val isAllowed = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (isOn && !isAllowed) askForMicrophone.launch(Manifest.permission.RECORD_AUDIO) else setAnswersToName(isOn)
        }
        SwitchRow("Learn from my tasks", "Similar tasks get faster. Kept only on this phone.", isLearning) {
            isLearning = it
            app.isLearning = it
        }
        if (learned > 0) {
            SettingRow("Forget what it learned", if (learned == 1) "1 task" else "$learned tasks", onClick = {
                app.lessons.forget()
                learned = 0
            })
        }
        SettingRow("Report a problem or an idea", "Opens Giko's page on GitHub", onClick = { links.openUri(ISSUES) })
        Text(
            "Your tasks and the screens it works on go only to the AI you chose.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
        About()
    }
}

@Composable
private fun About() {
    val links = LocalUriHandler.current
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Open the website") { links.openUri(WEBSITE) }.padding(12.dp),
        Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally,
    ) {
        Text("Giko ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelLarge)
        Text("Made by Dhiraj Sharma", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

private const val WEBSITE = "https://sharmadhiraj.com/"
private const val ISSUES = "https://github.com/sharmadhiraj/giko/issues"

@Composable
private fun SwitchRow(title: String, detail: String, isOn: Boolean, isEnabled: Boolean = true, onChange: (Boolean) -> Unit) = SettingRow(
    title, detail,
    Modifier.semantics {
        role = Role.Switch
        toggleableState = ToggleableState(isOn)
    },
    isEnabled, onClick = { onChange(!isOn) },
) { Switch(isOn, onCheckedChange = null, enabled = isEnabled) }

@Composable
private fun SettingRow(title: String, detail: String, modifier: Modifier = Modifier, isEnabled: Boolean = true, onClick: () -> Unit, end: @Composable () -> Unit = {}) =
    Surface(onClick, modifier.fillMaxWidth(), isEnabled, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.padding(start = 12.dp)) { end() }
        }
    }

private fun Context.openAppSettings() =
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
