package com.sharmadhiraj.giko

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Where the person wants tasks done: in the background, or on their screen where they can watch. */
class WorkPlace(context: Context) {
    private val store = context.getSharedPreferences("work", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(store.getBoolean(ON_SCREEN, false))
    val isOnScreen: StateFlow<Boolean> get() = current

    fun choose(isOnScreen: Boolean) {
        store.edit { putBoolean(ON_SCREEN, isOnScreen) }
        current.value = isOnScreen
    }

    private companion object {
        const val ON_SCREEN = "onScreen"
    }
}
