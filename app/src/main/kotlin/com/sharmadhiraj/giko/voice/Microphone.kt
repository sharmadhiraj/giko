package com.sharmadhiraj.giko.voice

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** One listener at a time: while a page listens to the person, nothing listens for the name. */
object Microphone {
    private val user = MutableStateFlow<Any?>(null)
    val isFree: Flow<Boolean> = user.map { it == null }

    fun take(by: Any) {
        user.value = by
    }

    fun giveBack(by: Any) {
        user.compareAndSet(by, null)
    }
}
