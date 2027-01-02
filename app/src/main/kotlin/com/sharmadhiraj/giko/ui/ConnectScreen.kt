package com.sharmadhiraj.giko.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.TileService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.setup.PairingService
import com.sharmadhiraj.giko.setup.Phone
import com.sharmadhiraj.giko.setup.SetupStep
import kotlinx.coroutines.delay

/** The whole way at a glance. It follows along while the person works in the phone's settings. */
@Composable
fun ConnectScreen(phone: Phone) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val lifecycle = LocalLifecycleOwner.current
    val step by produceState(phone.setupStep, phone, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = phone.setupStep
                delay(LOOK_AGAIN_MILLIS)
            }
        }
    }
    var isRefused by rememberSaveable { mutableStateOf(false) }
    val startPairing = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        if (isAllowed) {
            PairingService.start(context)
            context.openWirelessDebugging()
        } else if (isRefused) {
            context.openNotificationSettings()
        }
        isRefused = !isAllowed
    }
    Screen(
        "Set up Giko", note = "Only once. No root, no computer.", isBranded = true,
        bottom = {
            MainButton(if (isRefused) "Allow notifications" else step.action) {
                when (step) {
                    SetupStep.WIFI -> context.open(Intent(Settings.Panel.ACTION_WIFI))
                    SetupStep.DEVELOPER_OPTIONS -> context.open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
                    SetupStep.WIRELESS_DEBUGGING, SetupStep.PAIRING -> startPairing.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            TextButton({ links.openUri(SETUP_VIDEO) }, Modifier.fillMaxWidth()) { Text("Watch the setup (37 seconds)", textAlign = TextAlign.Center) }
        },
    ) {
        if (isRefused) Text("You type the pairing code into a notification, so Giko needs to show one.", color = MaterialTheme.colorScheme.error)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { SetupStep.entries.forEach { StepCard(it, step) } }
    }
}

/** Some brands let the app connect, but not touch anything until this switch is on. */
@Composable
fun OneMoreSwitch(onCheck: () -> Unit) {
    val context = LocalContext.current
    LifecycleResumeEffect(Unit) {
        onCheck()
        onPauseOrDispose { }
    }
    val line = when (brand) {
        Brand.XIAOMI -> "Turn on \"USB debugging (Security settings)\". It is not the same as \"USB debugging\"."
        Brand.OPPO -> "Turn off \"Permission monitoring\". On some phones: turn on \"Disable permission monitoring\"."
        else -> "Look near \"USB debugging\" for a security switch that lets debugging control the phone, and turn it on."
    }
    Screen(
        "One more switch", note = "Only once. No root, no computer.", isBranded = true,
        bottom = { MainButton("Open developer options") { context.open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } },
    ) { StepLines(listOf(line, "Come back here.")) }
}

private enum class Brand { SAMSUNG, XIAOMI, OPPO, OTHER }

private val brand = when (Build.MANUFACTURER.lowercase()) {
    "samsung" -> Brand.SAMSUNG
    "xiaomi", "redmi", "poco" -> Brand.XIAOMI
    "oppo", "realme", "oneplus" -> Brand.OPPO
    else -> Brand.OTHER
}

private val SetupStep.title
    get() = when (this) {
        SetupStep.WIFI -> "Connect to Wi-Fi"
        SetupStep.DEVELOPER_OPTIONS -> "Unlock developer options"
        SetupStep.WIRELESS_DEBUGGING -> "Switch on Wireless debugging"
        SetupStep.PAIRING -> "Type the pairing code"
    }

private val SetupStep.lines
    get() = when (this) {
        SetupStep.WIFI -> listOf("Android allows this setup only on Wi-Fi.")
        SetupStep.DEVELOPER_OPTIONS -> listOfNotNull("Tap Software information.".takeIf { brand == Brand.SAMSUNG }, "Tap Build number 7 times.", "Come back here.")
        SetupStep.WIRELESS_DEBUGGING -> listOf("Use the switch at the top of the page, and stay there.")
        SetupStep.PAIRING -> listOfNotNull(
            "Tap \"Pair device with pairing code\" and read the 6 digits.",
            "Your notifications open by themselves. Tap Enter code and type the digits.",
            "No field for the code? Set the notification style to Android in the phone's settings.".takeIf { brand == Brand.XIAOMI },
        )
    }

private val SetupStep.action
    get() = when (this) {
        SetupStep.WIFI -> "Choose a network"
        SetupStep.DEVELOPER_OPTIONS -> "Open About phone"
        SetupStep.WIRELESS_DEBUGGING, SetupStep.PAIRING -> "Open Wireless debugging"
    }

/** The last two steps happen on the same page of the settings, so both are open before the person goes there. */
@Composable
private fun StepCard(step: SetupStep, current: SetupStep) {
    val isDone = step < current
    val isOpen = step == current || current == SetupStep.WIRELESS_DEBUGGING && step == SetupStep.PAIRING
    Surface(
        Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = if (isOpen) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = if (isOpen) 16.dp else 6.dp), Arrangement.spacedBy(16.dp)) {
            StepSign(step, isDone, isOpen)
            Column(Modifier.weight(1f).align(Alignment.CenterVertically), Arrangement.spacedBy(8.dp)) {
                Text(
                    step.title, style = MaterialTheme.typography.titleMedium,
                    color = if (isOpen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isOpen) StepLines(step.lines)
            }
        }
    }
}

@Composable
private fun StepSign(step: SetupStep, isDone: Boolean, isOpen: Boolean) {
    val (back, front) = when {
        isOpen -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        isDone -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(Modifier.size(32.dp).background(back, CircleShape), contentAlignment = Alignment.Center) {
        if (isDone) Icon(painterResource(R.drawable.ic_done), "Done", Modifier.size(20.dp), tint = front)
        else Text("${step.ordinal + 1}", color = front, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun StepLines(lines: List<String>) = lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }

/** Opens the page itself, the same way as holding its Quick Settings tile. Phones without it get the list with the right row marked. */
private fun Context.openWirelessDebugging() {
    val tile = ComponentName(SETTINGS_APP, "$SETTINGS_APP.development.qstile.DevelopmentTiles\$WirelessDebugging")
    val page = Intent(TileService.ACTION_QS_TILE_PREFERENCES).setPackage(SETTINGS_APP).putExtra(Intent.EXTRA_COMPONENT_NAME, tile)
    val list = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).putExtra(":settings:fragment_args_key", "toggle_adb_wireless")
    if (packageManager.resolveActivity(page, 0) != null) open(page) else open(list)
}

private fun Context.openNotificationSettings() =
    open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

private const val SETTINGS_APP = "com.android.settings"
private const val SETUP_VIDEO = "https://youtu.be/6ucDV3XlGcM"
private const val LOOK_AGAIN_MILLIS = 1_000L

/** Not every phone has every settings page. */
private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
