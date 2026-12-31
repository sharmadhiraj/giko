package com.sharmadhiraj.giko.ready

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.isVisible
import com.sharmadhiraj.giko.ui.GLOW

/** Turns around the floating button while Giko works. White below the colours, so that it shows on any app. */
class WorkingRing(context: Context, private val thickness: Float) : View(context) {
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        setShadowLayer(thickness, 0f, 0f, SHADOW)
    }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = thickness
        strokeCap = Paint.Cap.ROUND
    }
    private val turned = Matrix()
    private val motion = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = TURN_MILLIS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener { invalidate() }
    }

    fun show(isWorking: Boolean) {
        isVisible = isWorking
        if (!isWorking) motion.cancel() else if (!motion.isStarted) motion.start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        motion.cancel()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        val colors = listOf(Color.TRANSPARENT) + GLOW.take(3).map { it.toArgb() } + Color.TRANSPARENT
        arc.shader = SweepGradient(width / 2f, height / 2f, colors.toIntArray(), floatArrayOf(0f, 0.25f, 0.5f, ARC, 1f))
    }

    override fun onDraw(canvas: Canvas) {
        val middle = width / 2f
        val radius = middle - thickness * 1.8f
        val turn = motion.animatedValue as Float
        canvas.drawCircle(middle, middle, radius + thickness * 0.75f, disc)
        arc.shader.setLocalMatrix(turned.apply { setRotate(turn, middle, middle) })
        canvas.drawArc(middle - radius, middle - radius, middle + radius, middle + radius, turn, ARC * 360, false, arc)
    }

    private companion object {
        const val TURN_MILLIS = 1_100L
        const val ARC = 0.8f
        val SHADOW = Color.argb(90, 20, 10, 60)
    }
}
