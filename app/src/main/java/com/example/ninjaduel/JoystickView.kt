package com.example.ninjaduel

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * Virtual analog joystick.
 * - Reports normalized axes via [onMove] where x/y are in [-1, 1].
 * - Supports multi-touch by tracking its own active pointer.
 * - Small deadzone prevents accidental drift.
 */
class JoystickView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onMove: (x: Float, y: Float) -> Unit = { _, _ -> }

    /** Deadzone as fraction of radius (0..1). */
    var deadzone: Float = 0.16f

    private val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        style = Paint.Style.FILL
        alpha = 150
    }
    private val baseStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        alpha = 180
    }
    private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#60A5FA")
        style = Paint.Style.FILL
        alpha = 210
    }
    private val knobStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#DBEAFE")
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        alpha = 220
    }

    private var centerX = 0f
    private var centerY = 0f
    private var baseRadius = 0f
    private var knobRadius = 0f

    private var knobX = 0f
    private var knobY = 0f
    private var activePointerId = -1

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        baseRadius = min(w, h) * 0.38f
        knobRadius = min(w, h) * 0.16f
        resetKnob()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawCircle(centerX, centerY, baseRadius, basePaint)
        canvas.drawCircle(centerX, centerY, baseRadius, baseStroke)
        // subtle cross guide
        val g = baseRadius * 0.35f
        baseStroke.alpha = 70
        canvas.drawLine(centerX - g, centerY, centerX + g, centerY, baseStroke)
        canvas.drawLine(centerX, centerY - g, centerX, centerY + g, baseStroke)
        baseStroke.alpha = 180

        canvas.drawCircle(knobX, knobY, knobRadius, knobPaint)
        canvas.drawCircle(knobX, knobY, knobRadius, knobStroke)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (activePointerId == -1) {
                    val index = event.actionIndex
                    val x = event.getX(index)
                    val y = event.getY(index)
                    // accept touch anywhere inside view
                    activePointerId = event.getPointerId(index)
                    updateKnob(x, y)
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (activePointerId != -1) {
                    val index = event.findPointerIndex(activePointerId)
                    if (index >= 0) {
                        updateKnob(event.getX(index), event.getY(index))
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                val pointerId = event.getPointerId(event.actionIndex)
                if (pointerId == activePointerId) {
                    activePointerId = -1
                    resetKnob()
                    return true
                }
            }
        }
        return activePointerId != -1 || super.onTouchEvent(event)
    }

    private fun updateKnob(touchX: Float, touchY: Float) {
        val dx = touchX - centerX
        val dy = touchY - centerY
        val dist = hypot(dx, dy)
        val clamped = min(dist, baseRadius)
        val angle = atan2(dy, dx)
        knobX = centerX + cos(angle) * clamped
        knobY = centerY + sin(angle) * clamped
        invalidate()

        val nx = if (baseRadius == 0f) 0f else (knobX - centerX) / baseRadius
        val ny = if (baseRadius == 0f) 0f else (knobY - centerY) / baseRadius
        val mag = hypot(nx, ny)
        if (mag < deadzone) {
            onMove(0f, 0f)
        } else {
            // rescale after deadzone for smoother control
            val scale = ((mag - deadzone) / (1f - deadzone)).coerceIn(0f, 1f)
            onMove((nx / mag) * scale, (ny / mag) * scale)
        }
    }

    private fun resetKnob() {
        knobX = centerX
        knobY = centerY
        invalidate()
        onMove(0f, 0f)
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
}
