package com.sharmadhiraj.giko.helper

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.input.InputManager
import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent

/** Sends touches and keys to one display. */
@SuppressLint("PrivateApi", "BlockedPrivateApi")
class Touch(private val displayId: Int) {
    private val manager = ShellProcess.context.getSystemService(Context.INPUT_SERVICE) as InputManager
    private val inject = InputManager::class.java.getMethod("injectInputEvent", InputEvent::class.java, Int::class.java)
    private val setDisplay = InputEvent::class.java.getMethod("setDisplayId", Int::class.java)

    fun tap(x: Float, y: Float, holdMillis: Long = TAP_MILLIS) {
        val down = SystemClock.uptimeMillis()
        motion(MotionEvent.ACTION_DOWN, down, x, y)
        SystemClock.sleep(holdMillis)
        motion(MotionEvent.ACTION_UP, down, x, y)
    }

    fun swipe(x: Float, fromY: Float, toY: Float) {
        val down = SystemClock.uptimeMillis()
        motion(MotionEvent.ACTION_DOWN, down, x, fromY)
        for (step in 1..SWIPE_STEPS) {
            SystemClock.sleep(SWIPE_STEP_MILLIS)
            motion(MotionEvent.ACTION_MOVE, down, x, fromY + (toY - fromY) * step / SWIPE_STEPS)
        }
        SystemClock.sleep(SWIPE_HOLD_MILLIS)
        motion(MotionEvent.ACTION_UP, down, x, toY)
    }

    fun key(code: Int) {
        val now = SystemClock.uptimeMillis()
        send(keyEvent(now, KeyEvent.ACTION_DOWN, code))
        send(keyEvent(now, KeyEvent.ACTION_UP, code))
    }

    /** Works for plain Latin text only. Returns false when the text has other characters. */
    fun keys(text: String): Boolean {
        val events = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(text.toCharArray()) ?: return false
        events.forEach { send(KeyEvent(it).apply { source = InputDevice.SOURCE_KEYBOARD }) }
        return true
    }

    private fun keyEvent(time: Long, action: Int, code: Int) = KeyEvent(
        time, time, action, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, 0, InputDevice.SOURCE_KEYBOARD,
    )

    private fun motion(action: Int, down: Long, x: Float, y: Float) {
        val finger = MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_FINGER }
        val point = MotionEvent.PointerCoords().apply { this.x = x; this.y = y; pressure = 1f; size = 1f }
        send(
            MotionEvent.obtain(
                down, SystemClock.uptimeMillis(), action, 1, arrayOf(finger), arrayOf(point), 0, 0, 1f, 1f, 0, 0,
                InputDevice.SOURCE_TOUCHSCREEN, 0,
            ),
        )
    }

    private fun send(event: InputEvent) {
        setDisplay.invoke(event, displayId)
        check(inject.invoke(manager, event, WAIT_FOR_FINISH) as Boolean) { "The app did not take the touch" }
    }

    private companion object {
        const val TAP_MILLIS = 60L
        const val SWIPE_STEPS = 16
        const val SWIPE_STEP_MILLIS = 15L
        const val SWIPE_HOLD_MILLIS = 120L
        const val WAIT_FOR_FINISH = 2
    }
}
