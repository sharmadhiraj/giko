package com.sharmadhiraj.giko.helper

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Display
import android.view.KeyEvent
import kotlin.math.min

/** A second screen nobody sees. Apps opened on it run as usual while the person keeps using the phone. */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi", "WrongConstant")
class HiddenScreen : Screen() {
    override val width: Int
    override val height: Int
    override val id: Int get() = display.display.displayId

    private val frames = HandlerThread("frames").apply { start() }
    private val reader: ImageReader
    private val display: VirtualDisplay
    private var lastFrame: Image? = null
    private var shownTask: Int? = null
    private val power = PhonePower()

    /** Android 13 and newer phones may give the hidden screen its own sleep. A Samsung with Android 16 does not. */
    private val hasOwnPower by lazy {
        runCatching { Display::class.java.getMethod("getDisplayGroupId").invoke(display.display) as Int != DEFAULT_GROUP }.getOrDefault(false)
    }

    init {
        val mode = mainDisplay().mode
        val scale = min(1f, MAX_WIDTH / min(mode.physicalWidth, mode.physicalHeight).toFloat())
        width = (min(mode.physicalWidth, mode.physicalHeight) * scale).toInt() and 1.inv()
        height = (maxOf(mode.physicalWidth, mode.physicalHeight) * scale).toInt() and 1.inv()
        val density = (currentDensity() * scale).toInt()
        reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        reader.setOnImageAvailableListener(::keepFrame, Handler(frames.looper))
        display = displays.createVirtualDisplay("Giko", width, height, density, reader.surface, flags())
        runCatching {
            val windowManager = ShellProcess.systemService("window", "android.view.IWindowManager")
            windowManager.javaClass.getMethod("setDisplayImePolicy", Int::class.java, Int::class.java)
                .invoke(windowManager, id, IME_HIDDEN)
        }
    }

    /** The resources of this process keep the display size from its start, also after the person changed it in the settings. */
    @Suppress("DEPRECATION")
    private fun currentDensity() = DisplayMetrics().also(mainDisplay()::getRealMetrics).densityDpi

    /** The hidden screen falls asleep with the phone. Where Android allows it, only the hidden one wakes up. */
    override fun prepare(touch: Touch) {
        if (!hasOwnPower) power.stayAwake()
        if (isOn) return
        if (hasOwnPower) touch.key(KeyEvent.KEYCODE_WAKEUP) else power.wake()
        SystemClock.sleep(WAKE_MILLIS)
    }

    override fun rest() = power.release()

    private val isOn get() = display.display.state == Display.STATE_ON

    override fun show() {
        val task = checkNotNull(topTask()) { "No app is open" }.id
        moveTask(task, Display.DEFAULT_DISPLAY)
        shownTask = task
    }

    override fun hide() {
        shownTask?.let { moveTask(it, id) }
        shownTask = null
    }

    @Synchronized
    override fun picture(maxHeight: Int): ByteArray {
        val frame = checkNotNull(lastFrame) { "The screen has no picture yet" }
        val plane = frame.planes[0]
        val rowPixels = plane.rowStride / plane.pixelStride
        val padded = Bitmap.createBitmap(rowPixels, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(plane.buffer.rewind())
        return Bitmap.createBitmap(padded, 0, 0, width, height).toJpeg(maxHeight)
    }

    @Synchronized
    override fun release() {
        power.release()
        display.release()
        lastFrame?.close()
        lastFrame = null
        reader.close()
        frames.quitSafely()
    }

    @Synchronized
    private fun keepFrame(reader: ImageReader) {
        val newest = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return
        lastFrame?.close()
        lastFrame = newest
    }

    private fun flags(): Int {
        var flags = DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION or
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY or
            SUPPORTS_TOUCH or DESTROY_CONTENT_ON_REMOVAL or
            TRUSTED or OWN_DISPLAY_GROUP or ALWAYS_UNLOCKED or TOUCH_FEEDBACK_DISABLED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) flags = flags or OWN_FOCUS
        return flags
    }

    private companion object {
        const val MAX_WIDTH = 1080
        const val WAKE_MILLIS = 400L
        const val DEFAULT_GROUP = 0
        const val IME_HIDDEN = 2
        const val SUPPORTS_TOUCH = 1 shl 6
        const val DESTROY_CONTENT_ON_REMOVAL = 1 shl 8
        const val TRUSTED = 1 shl 10
        const val OWN_DISPLAY_GROUP = 1 shl 11
        const val ALWAYS_UNLOCKED = 1 shl 12
        const val TOUCH_FEEDBACK_DISABLED = 1 shl 13
        const val OWN_FOCUS = 1 shl 14
    }
}
