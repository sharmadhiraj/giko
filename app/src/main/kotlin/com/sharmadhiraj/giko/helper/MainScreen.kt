package com.sharmadhiraj.giko.helper

import android.app.KeyguardManager
import android.graphics.BitmapFactory
import android.graphics.Point
import android.view.Display

/** The screen the person looks at. They see every step and can use the phone at the same time. */
class MainScreen : Screen() {
    override val id = Display.DEFAULT_DISPLAY
    override val width get() = size().x
    override val height get() = size().y
    private val lock = ShellProcess.context.getSystemService(KeyguardManager::class.java)
    private var workTask: Int? = null

    override fun prepare(touch: Touch) {
        check(mainDisplay().state == Display.STATE_ON && !lock.isKeyguardLocked) { "The phone is locked. Ask the person to unlock it." }
    }

    /** Remembers which app the agent works in, so [show] can go back to it. */
    fun noteTask() {
        topTask()?.takeUnless { it.packageName == OWN_PACKAGE }?.let { workTask = it.id }
    }

    override fun picture(maxHeight: Int): ByteArray {
        val process = ProcessBuilder("screencap", "-p").start()
        val picture = process.inputStream.use(BitmapFactory::decodeStream)
        return checkNotNull(picture) { "The screen has no picture" }.toJpeg(maxHeight)
    }

    override fun show() = bringToFront(checkNotNull(workTask) { "No app is open" })

    override fun hide() = Unit

    override fun release() = Unit

    @Suppress("DEPRECATION")
    private fun size() = Point().also(mainDisplay()::getRealSize)
}
