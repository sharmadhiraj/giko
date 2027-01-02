package com.sharmadhiraj.giko.ready

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import androidx.core.view.isVisible
import com.sharmadhiraj.giko.R
import kotlin.math.hypot

/** The cross at the bottom of the screen while the floating button is dragged. Its places are counted like those of the button. */
class CloseTarget(context: Context, private val windows: WindowManager) {
    private val density = context.resources.displayMetrics.density
    private val size = (SIZE_DP * density).toInt()
    private val circle = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setStroke(density.toInt(), EDGE)
    }
    private val view = ImageView(context).apply {
        setImageResource(R.drawable.ic_close)
        val padding = (PADDING_DP * density).toInt()
        setPadding(padding, padding, padding, padding)
        background = circle
        isVisible = false
    }
    private val position = WindowManager.LayoutParams(
        size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    val middle get() = Point(position.x + size / 2, position.y + size / 2)

    /** The button is over the cross: letting go closes Giko. */
    var isReached = false
        private set

    init {
        windows.addView(view, position)
    }

    fun show(area: Rect) {
        position.x = (area.width() - size) / 2
        position.y = area.height() - size - (MARGIN_DP * density).toInt()
        windows.updateViewLayout(view, position)
        isReached = false
        circle.setColor(WAITS)
        view.isVisible = true
        view.alpha = 0f
        view.scaleX = SMALL
        view.scaleY = SMALL
        view.animate().alpha(1f).setDuration(MILLIS).start()
    }

    fun hide() {
        view.animate().cancel()
        view.isVisible = false
    }

    /** [x] and [y]: where the middle of the button would be without the pull of the cross. */
    fun follow(x: Int, y: Int) {
        val isNear = hypot((x - middle.x).toFloat(), (y - middle.y).toFloat()) < PULL_DP * density
        if (isNear == isReached) return
        isReached = isNear
        circle.setColor(if (isNear) CLOSES else WAITS)
        val scale = if (isNear) 1f else SMALL
        view.animate().alpha(1f).scaleX(scale).scaleY(scale).setDuration(MILLIS).start()
        if (isNear) view.performHapticFeedback(HapticFeedbackConstants.GESTURE_START)
    }

    fun remove() = windows.removeView(view)

    private companion object {
        const val SIZE_DP = 88
        const val PADDING_DP = 26
        const val MARGIN_DP = 24
        const val PULL_DP = 72
        const val SMALL = 0.72f
        const val MILLIS = 140L
        val WAITS = Color.argb(225, 32, 30, 43)
        val CLOSES = Color.rgb(217, 48, 62)
        val EDGE = Color.argb(110, 255, 255, 255)
    }
}
