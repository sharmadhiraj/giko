package com.sharmadhiraj.giko.helper

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.view.Display
import android.view.KeyEvent

/**
 * On many phones the hidden screen is only awake together with the phone. So the phone stays awake, dimmed, while a task runs. One that
 * sleeps is woken, and sleeps again afterwards. Switching only the panel off was tried: a Samsung lights it again every second.
 */
class PhonePower {
    private val power = ShellProcess.context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val keyguard = ShellProcess.context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private val keys = Touch(Display.DEFAULT_DISPLAY)

    @Suppress("DEPRECATION")
    private val lock = power.newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK or PowerManager.ON_AFTER_RELEASE, "giko:task").apply { setReferenceCounted(false) }
    private var wasAsleep = false

    /** Called again with every step, so an app that is killed does not keep the phone awake for long. */
    fun stayAwake() {
        if (power.isInteractive) lock.acquire(STEP_MILLIS)
    }

    fun wake() {
        wasAsleep = true
        keys.key(KeyEvent.KEYCODE_WAKEUP)
        lock.acquire(STEP_MILLIS)
    }

    /** Not when the person has unlocked the phone meanwhile. */
    fun release() {
        if (lock.isHeld) lock.release()
        if (wasAsleep && power.isInteractive && keyguard.isKeyguardLocked) keys.key(KeyEvent.KEYCODE_SLEEP)
        wasAsleep = false
    }

    private companion object {
        const val STEP_MILLIS = 2 * 60_000L
    }
}
