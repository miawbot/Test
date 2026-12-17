package com.miiuuu.miuse.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * Sleek circular progress gauge for weekly AI token quota with smooth sweep animation.
 */
class CircularTokenRingView(
    context: Context,
    private val percent: Int,
    private val ringColor: Int,
    private val trackColor: Int,
    private val textColor: Int,
    private val strokeDp: Float = 4.2f,
    private val labelTextSizeSp: Float = 11f
) : View(context) {

    private var sweepRatio = 0f
    private var anim: ValueAnimator? = null
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val rectF = RectF()

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val target = if (percent in 0..100) (percent / 100f).coerceIn(0.03f, 1f) else 0f
        if (target <= 0f) {
            sweepRatio = 0f
            invalidate()
            return
        }
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, target).apply {
            duration = 620L
            interpolator = DecelerateInterpolator(2.2f)
            addUpdateListener {
                sweepRatio = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val d = resources.displayMetrics.density
        val stroke = strokeDp * d
        val inset = stroke / 2f + d
        val s = minOf(w, h)
        val ox = (w - s) / 2f
        val oy = (h - s) / 2f
        rectF.set(ox + inset, oy + inset, ox + s - inset, oy + s - inset)

        trackPaint.color = trackColor
        trackPaint.strokeWidth = stroke
        canvas.drawOval(rectF, trackPaint)

        if (sweepRatio > 0f) {
            arcPaint.color = ringColor
            arcPaint.strokeWidth = stroke
            canvas.drawArc(rectF, -90f, 360f * sweepRatio, false, arcPaint)
        }

        val label = if (percent in 0..100) "$percent%" else "—"
        textPaint.color = textColor
        textPaint.textSize = labelTextSizeSp * resources.displayMetrics.scaledDensity
        val fm = textPaint.fontMetrics
        val baseline = oy + s / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, ox + s / 2f, baseline, textPaint)
    }
}

/**
 * Calm breathing emerald status dot for live / warm processes.
 */
class LivePulseDotView(
    context: Context,
    private val dotColor: Int = Color.parseColor("#10B981")
) : View(context) {

    private var pulse = 0f
    private var anim: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1600L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            addUpdateListener {
                pulse = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy)
        if (r <= 0f) return

        // Expanding translucent halo
        val haloAlpha = ((1f - pulse) * 110f).toInt().coerceIn(0, 110)
        paint.color = Color.argb(haloAlpha, Color.red(dotColor), Color.green(dotColor), Color.blue(dotColor))
        canvas.drawCircle(cx, cy, r * (0.45f + 0.55f * pulse), paint)

        // Solid crisp core dot
        paint.color = dotColor
        canvas.drawCircle(cx, cy, r * 0.45f, paint)
    }
}
