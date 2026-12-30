package com.mili.app.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.mili.app.core.Phase

/**
 * The floating bubble. Tap opens Mili, drag moves it, long press stops the session.
 */
class BubbleView(context: Context) : View(context) {

    var onTap: (() -> Unit)? = null
    var onLongPress: (() -> Unit)? = null
    var onDrag: ((Float, Float) -> Unit)? = null

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var downTime = 0L
    private var dragging = false
    private var longFired = false

    private var phase: Phase = Phase.LISTENING

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setPhase(p: Phase) {
        phase = p
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) / 2f
        val t = (SystemClock.uptimeMillis() % 2600L) / 2600f

        glowPaint.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(0x6622D3EE.toInt(), 0x00000000),
            floatArrayOf(0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, glowPaint)

        ringPaint.shader = LinearGradient(
            cx - r, cy - r, cx + r, cy + r,
            intArrayOf(0xFF22D3EE.toInt(), 0xFF6366F1.toInt(), 0xFFA855F7.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        ringPaint.strokeWidth = r * 0.16f
        canvas.drawCircle(cx, cy, r * 0.74f, ringPaint)

        discPaint.shader = RadialGradient(
            cx, cy, r * 0.66f,
            intArrayOf(0xFF1B2130.toInt(), 0xFF070910.toInt()),
            null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r * 0.64f, discPaint)

        val bars = 5
        val barW = r * 0.10f
        val gap = r * 0.19f
        val startX = cx - (gap * (bars - 1)) / 2f
        for (i in 0 until bars) {
            val wave = 0.3f + 0.7f * (0.5f + 0.5f * kotlin.math.sin(
                (t * 2f * Math.PI).toFloat() + i * 0.8f
            ))
            val bh = r * 0.78f * wave
            barPaint.color = Color.WHITE
            barPaint.alpha = 230
            val x = startX + i * gap
            canvas.drawRoundRect(
                x - barW / 2f, cy - bh / 2f, x + barW / 2f, cy + bh / 2f,
                barW / 2f, barW / 2f, barPaint
            )
        }

        if (phase == Phase.ACTING || phase == Phase.LISTENING) {
            postInvalidateOnAnimation()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastX = downX
                lastY = downY
                downTime = SystemClock.uptimeMillis()
                dragging = false
                longFired = false
                postDelayed({
                    if (!dragging && !longFired) {
                        longFired = true
                        onLongPress?.invoke()
                    }
                }, 550)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - lastX
                val dy = event.rawY - lastY
                if (Math.abs(event.rawX - downX) > 12f || Math.abs(event.rawY - downY) > 12f) {
                    dragging = true
                    onDrag?.invoke(dx, dy)
                }
                lastX = event.rawX
                lastY = event.rawY
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (!dragging && !longFired && SystemClock.uptimeMillis() - downTime < 550) {
                    onTap?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
