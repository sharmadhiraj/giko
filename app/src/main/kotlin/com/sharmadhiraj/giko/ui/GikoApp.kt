package com.sharmadhiraj.giko.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sharmadhiraj.giko.App
import com.sharmadhiraj.giko.agent.AgentService
import com.sharmadhiraj.giko.ready.ReadyService
import com.sharmadhiraj.giko.setup.PhoneState
import kotlinx.coroutines.launch

private enum class Place { HOME, SETTINGS, AI }

@Composable
fun GikoApp(app: App) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val phone by app.phone.state.collectAsStateWithLifecycle()
    val task by app.agent.state.collectAsStateWithLifecycle()
    var ai by remember { mutableStateOf(app.aiSettings.load()) }
    var place by rememberSaveable { mutableStateOf(Place.HOME) }

    LifecycleResumeEffect(Unit) {
        if (!task.isRunning) scope.launch { app.phone.connect() }
        onPauseOrDispose { }
    }
    var answersToName by remember { mutableStateOf(false) }
    LifecycleResumeEffect(place) {
        answersToName = ReadyService.answersToName(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(phone) { if (phone == PhoneState.READY) ReadyService.startIfWanted(context) }
    AppTheme {
        Surface(Modifier.fillMaxSize()) {
            when {
                task.task.isNotEmpty() -> TaskScreen(app.agent, app.voice, task, onStop = { AgentService.stop(context) })
                phone == PhoneState.NOT_PAIRED -> ConnectScreen(app.phone)
                phone == PhoneState.RESTRICTED -> OneMoreSwitch { scope.launch { app.phone.connect() } }
                !ai.isComplete || place == Place.AI -> {
                    val isFirstTime = !ai.isComplete
                    BackHandler(enabled = !isFirstTime) { place = Place.SETTINGS }
                    AiScreen(ai, app.aiSettings::load, onBack = if (isFirstTime) null else ({ place = Place.SETTINGS })) {
                        app.aiSettings.save(it)
                        ai = it
                        place = if (isFirstTime) Place.HOME else Place.SETTINGS
                    }
                }
                place == Place.SETTINGS -> SettingsScreen(app, ai, onEditAi = { place = Place.AI }, onBack = { place = Place.HOME })
                else -> HomeScreen(
                    phone, app.workPlace, remember { app.lessons.favourites(3) }, answersToName = answersToName, onStart = { app.startTask(it, isSpoken = false) }, onSpeak = { context.startActivity(AskActivity.intent(context)) },
                    onReconnect = { scope.launch { app.phone.connect() } }, onSettings = { place = Place.SETTINGS },
                )
            }
        }
    }
}
