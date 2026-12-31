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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.sharmadhiraj.giko.setup.PairingService
import com.sharmadhiraj.giko.setup.Phone

@Composable
fun ConnectScreen(phone: Phone) {
    val context = LocalContext.current
    var hasWifi by remember { mutableStateOf(phone.hasWifi) }
    var hasDeveloperOptions by remember { mutableStateOf(phone.hasDeveloperOptions) }
    LifecycleResumeEffect(phone) {
        hasWifi = phone.hasWifi
        hasDeveloperOptions = phone.hasDeveloperOptions
        onPauseOrDispose { }
    }
    val startPairing = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isAllowed ->
        if (isAllowed) {
            PairingService.start(context)
            context.openWirelessDebugging()
        } else {
            context.openNotificationSettings()
        }
    }

    val step = when {
        !hasWifi -> SetupStep("Connect to Wi-Fi", listOf("Android only allows this setup on Wi-Fi."), "Choose a network") {
            context.open(Intent(Settings.Panel.ACTION_WIFI))
        }
        !hasDeveloperOptions -> SetupStep(
            "Unlock developer options",
            listOfNotNull("Tap Software information.".takeIf { brand == Brand.SAMSUNG }, "Tap Build number 7 times.", "Come back here."), "Open About phone",
        ) { context.open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }
        else -> SetupStep(
            "Connect this phone",
            listOfNotNull(
                "Switch on Wireless debugging at the top.",
                "Tap \"Pair device with pairing code\" and leave the code on the screen.",
                "Pull down your notifications and type the code into ours. You come back here by yourself.",
                "No field for the code? Set the notification style to Android in the phone's settings.".takeIf { brand == Brand.XIAOMI },
            ),
            "Open Wireless debugging",
        ) { startPairing.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    StepPage(step)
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
    StepPage(SetupStep("One more switch", listOf(line, "Come back here."), "Open developer options") { context.open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) })
}

@Composable
private fun StepPage(step: SetupStep) = Screen(
    step.title, note = "Only once. No root, no computer.", bottom = { MainButton(step.action, onClick = step.onAction) },
) { step.lines.forEachIndexed { index, line -> StepCard(index + 1, line, isNumbered = step.lines.size > 1) } }

private enum class Brand { SAMSUNG, XIAOMI, OPPO, OTHER }

private val brand = when (Build.MANUFACTURER.lowercase()) {
    "samsung" -> Brand.SAMSUNG
    "xiaomi", "redmi", "poco" -> Brand.XIAOMI
    "oppo", "realme", "oneplus" -> Brand.OPPO
    else -> Brand.OTHER
}

private class SetupStep(val title: String, val lines: List<String>, val action: String, val onAction: () -> Unit)

@Composable
private fun StepCard(number: Int, text: String, isNumbered: Boolean) =
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(16.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            if (isNumbered) {
                Box(Modifier.size(32.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Text("$number", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        }
    }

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

/** Not every phone has every settings page. */
private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
