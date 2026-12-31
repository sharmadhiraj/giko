package com.sharmadhiraj.giko

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.core.content.edit
import com.sharmadhiraj.giko.agent.Agent
import com.sharmadhiraj.giko.agent.AgentService
import com.sharmadhiraj.giko.agent.InstalledApps
import com.sharmadhiraj.giko.agent.Lessons
import com.sharmadhiraj.giko.ai.AiSettingsStore
import com.sharmadhiraj.giko.setup.Phone
import com.sharmadhiraj.giko.voice.Voice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class App : Application() {
    val phone by lazy { Phone(this) }
    val agent by lazy { Agent(phone, InstalledApps(this), { lessons.takeIf { isLearning } }, isOpen) }
    val lessons by lazy { Lessons(filesDir.resolve("lessons.json")) }
    val voice by lazy { Voice(this) }
    val workPlace by lazy { WorkPlace(this) }
    val aiSettings by lazy { AiSettingsStore(this) }

    private val choices by lazy { getSharedPreferences("work", MODE_PRIVATE) }
    var isLearning: Boolean
        get() = choices.getBoolean("learn", true)
        set(value) = choices.edit { putBoolean("learn", value) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val openScreens = MutableStateFlow(0)

    /** True while the person looks at one of the app's own screens. */
    val isOpen: StateFlow<Boolean> = openScreens.map { it > 0 }.stateIn(scope, SharingStarted.Eagerly, false)

    fun startTask(task: String, isSpoken: Boolean) {
        agent.prepare(task, workPlace.isOnScreen.value, isSpoken)
        AgentService.start(this)
    }

    fun sayAloud(text: String) {
        scope.launch { voice.say(text) }
    }

    /** Outlives the sheet that asks for it. */
    fun closeTask() {
        scope.launch { agent.clear() }
    }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        voice.follow(agent.state, scope)
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) = openScreens.update { it + 1 }
            override fun onActivityStopped(activity: Activity) = openScreens.update { it - 1 }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
