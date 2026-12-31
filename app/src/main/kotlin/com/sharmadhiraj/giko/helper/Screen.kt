package com.sharmadhiraj.giko.helper

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.IBinder
import android.view.Display
import java.io.ByteArrayOutputStream
import kotlin.math.min

class TopTask(val id: Int, val packageName: String)

/** A display the agent works on: the hidden one, or the one the person looks at. */
@SuppressLint("PrivateApi", "DiscouragedPrivateApi", "BlockedPrivateApi")
abstract class Screen {
    abstract val id: Int
    abstract val width: Int
    abstract val height: Int

    protected val displays: DisplayManager = DisplayManager::class.java.getDeclaredConstructor(Context::class.java)
        .apply { isAccessible = true }.newInstance(ShellProcess.context)
    private val activityManager = ShellProcess.systemService("activity", "android.app.IActivityManager")
    private val taskManager = ShellProcess.systemService("activity_task", "android.app.IActivityTaskManager")

    private val windowManager = ShellProcess.systemService("window", "android.view.IWindowManager")

    /** While a window still slides in, a touch lands beside its target. */
    fun waitForAnimations() {
        windowManager.javaClass.getMethod("syncInputTransactions", Boolean::class.java).invoke(windowManager, true)
    }

    /** Makes sure the display can be used, or says why not. */
    abstract fun prepare(touch: Touch)

    abstract fun picture(maxHeight: Int): ByteArray

    /** Lets the person see and use the app the agent works in. */
    abstract fun show()

    /** Takes the app back after [show]. */
    abstract fun hide()

    /** The task is done, but its app stays open for the person to look at. */
    open fun rest() = Unit

    abstract fun release()

    fun start(intent: Intent) {
        val options = ActivityOptions.makeBasic().setLaunchDisplayId(id).toBundle()
        val result = activityManager.javaClass.getMethod(
            "startActivityAsUser", Class.forName("android.app.IApplicationThread"), String::class.java, Intent::class.java,
            String::class.java, IBinder::class.java, String::class.java, Int::class.java, Int::class.java,
            Class.forName("android.app.ProfilerInfo"), Bundle::class.java, Int::class.java,
        ).invoke(activityManager, null, ShellProcess.PACKAGE, intent, null, null, null, 0, 0, null, options, USER_CURRENT) as Int
        check(result >= 0) { "Android refused to open it (code $result)" }
    }

    fun topTask(): TopTask? {
        val tasks = taskManager.javaClass.getMethod("getAllRootTaskInfosOnDisplay", Int::class.java).invoke(taskManager, id)
        return (tasks as List<*>).firstNotNullOfOrNull { task ->
            val info = task!!.javaClass
            val activity = info.getField("topActivity").get(task) as ComponentName?
            activity?.let { TopTask(info.getField("taskId").getInt(task), it.packageName) }
        }
    }

    protected fun moveTask(taskId: Int, displayId: Int) {
        taskManager.javaClass.getMethod("moveRootTaskToDisplay", Int::class.java, Int::class.java)
            .invoke(taskManager, taskId, displayId)
    }

    protected fun bringToFront(taskId: Int) {
        taskManager.javaClass.getMethod("startActivityFromRecents", Int::class.java, Bundle::class.java).invoke(taskManager, taskId, null)
    }

    protected fun Bitmap.toJpeg(maxHeight: Int): ByteArray {
        val scale = min(1f, maxHeight / height.toFloat())
        val scaled = Bitmap.createScaledBitmap(this, (width * scale).toInt(), (height * scale).toInt(), true)
        return ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }.toByteArray()
    }

    protected fun mainDisplay(): Display = displays.getDisplay(Display.DEFAULT_DISPLAY)

    private companion object {
        const val JPEG_QUALITY = 70
        const val USER_CURRENT = -2
    }
}
