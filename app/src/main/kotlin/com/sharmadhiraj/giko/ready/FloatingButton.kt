package com.sharmadhiraj.giko.ready

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.edit
import com.sharmadhiraj.giko.R
import com.sharmadhiraj.giko.agent.TaskState
import com.sharmadhiraj.giko.ui.GLOW
import com.sharmadhiraj.giko.ui.GLOW_ASKS
import com.sharmadhiraj.giko.ui.GLOW_DONE
import kotlin.math.abs
import kotlin.math.hypot

/** The small round button at the side of the screen. Tap it to ask, drag it to move it. */
class FloatingButton(private val context: Context, private val onTap: () -> Unit) {
    private val windows = context.getSystemService(WindowManager::class.java)
    private val store = context.getSharedPreferences("button", Context.MODE_PRIVATE)
    private val size = pixels(SIZE_DP)
    private val circle = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        orientation = GradientDrawable.Orientation.TL_BR
    }
    private val spinner = ProgressBar(context).apply { indeterminateTintList = ColorStateList.valueOf(Color.WHITE) }
    private val view = FrameLayout(context).apply {
        background = circle
        addView(ImageView(context).apply { setImageResource(R.drawable.ic_giko) }, FrameLayout.LayoutParams(size * 3 / 5, size * 3 / 5, Gravity.CENTER))
        addView(spinner, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
    }
    private val position = WindowManager.LayoutParams(
        size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        val area = windows.currentWindowMetrics.bounds
        x = if (store.getBoolean("left", false)) 0 else area.width() - size
        y = store.getInt("y", area.height() * 2 / 5).coerceIn(0, area.height() - size)
    }

    init {
        view.setOnTouchListener(DragOrTap())
        view.setOnClickListener { onTap() }
        show(TaskState())
        windows.addView(view, position)
    }

    fun show(state: TaskState) {
        spinner.visibility = if (state.isRunning && state.question == null) View.VISIBLE else View.GONE
        val glow = if (state.question != null) GLOW_ASKS else if (state.outcome != null) GLOW_DONE else GLOW
        circle.colors = glow.take(3).map { it.toArgb() }.toIntArray()
        circle.alpha = if (state.task.isEmpty()) IDLE_ALPHA else 255
        view.contentDescription = when {
            state.question != null -> "Giko has a question"
            state.isRunning -> "Giko is working"
            state.outcome != null -> "Giko has finished"
            else -> "Ask Giko"
        }
    }

    /** The app's own screens do not need the button. */
    fun hideWhile(isAppOpen: Boolean) {
        view.visibility = if (isAppOpen) View.GONE else View.VISIBLE
    }

    /** The agent is about to touch this spot of the screen. */
    fun stepAside(spot: Point) {
        val corner = IntArray(2).also(view::getLocationOnScreen)
        val isInTheWay = spot.x in corner[0] - size / 2..corner[0] + size * 3 / 2 && spot.y in corner[1] - size / 2..corner[1] + size * 3 / 2
        if (!isInTheWay) return
        val isLowerHalf = corner[1] > windows.currentWindowMetrics.bounds.height() / 2
        moveTo(position.x, position.y + if (isLowerHalf) -size * 3 else size * 3)
    }

    fun remove() = windows.removeView(view)

    private inner class DragOrTap : View.OnTouchListener {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var startX = 0f
        private var startY = 0f
        private var fromX = 0
        private var fromY = 0
        private var isDragging = false

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouch(touched: View, event: MotionEvent): Boolean {
            val movedX = event.rawX - startX
            val movedY = event.rawY - startY
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    fromX = position.x
                    fromY = position.y
                    isDragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    isDragging = isDragging || hypot(movedX, movedY) > slop
                    if (isDragging) moveTo(fromX + movedX.toInt(), fromY + movedY.toInt())
                }
                MotionEvent.ACTION_UP -> if (isDragging) snapToSide() else touched.performClick()
            }
            return true
        }
    }

    private fun moveTo(x: Int, y: Int) {
        val area = windows.currentWindowMetrics.bounds
        position.x = x.coerceIn(0, area.width() - size)
        position.y = y.coerceIn(0, area.height() - size)
        windows.updateViewLayout(view, position)
    }

    private fun snapToSide() {
        val farRight = windows.currentWindowMetrics.bounds.width() - size
        val isLeft = position.x < abs(farRight - position.x)
        moveTo(if (isLeft) 0 else farRight, position.y)
        store.edit { putBoolean("left", isLeft).putInt("y", position.y) }
    }

    private fun pixels(dp: Int) = (dp * context.resources.displayMetrics.density).toInt()

    private companion object {
        const val SIZE_DP = 48
        const val IDLE_ALPHA = 190
    }
}
