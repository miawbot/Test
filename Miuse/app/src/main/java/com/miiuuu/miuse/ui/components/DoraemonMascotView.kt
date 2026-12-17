package com.miiuuu.miuse.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.sin

/**
 * Minimalist, high-craft vector Doraemon peeking tastefully from the top-right edge of the main frame.
 * Features natural periodic blinking, subtle breathing float, and a joyful spring bounce + bell wiggle on tap.
 */
class DoraemonMascotView(context: Context) : View(context) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rectF = RectF()
    private val path = Path()

    private var floatPhase = 0f
    private var blinkProgress = 0f // 0 = eyes open, 1 = eyes closed
    private var happyMode = false
    private var floatAnim: ValueAnimator? = null
    private var blinkAnim: ValueAnimator? = null
    private val handler = Handler(Looper.getMainLooper())

    private val blinkScheduler = object : Runnable {
        override fun run() {
            runBlink()
            handler.postDelayed(this, 3600L + (System.currentTimeMillis() % 2200L))
        }
    }

    init {
        isClickable = true
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        floatAnim?.cancel()
        floatAnim = ValueAnimator.ofFloat(0f, (Math.PI * 2.0).toFloat()).apply {
            duration = 3400L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            addUpdateListener {
                floatPhase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        handler.removeCallbacks(blinkScheduler)
        handler.postDelayed(blinkScheduler, 2000L)
    }

    override fun onDetachedFromWindow() {
        floatAnim?.cancel()
        blinkAnim?.cancel()
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    private fun runBlink() {
        blinkAnim?.cancel()
        blinkAnim = ValueAnimator.ofFloat(0f, 1f, 0f).apply {
            duration = 210L
            addUpdateListener {
                blinkProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun playHappyBounce() {
        happyMode = true
        invalidate()
        animate().cancel()
        scaleX = 0.88f
        scaleY = 0.88f
        rotation = -7f
        animate()
            .scaleX(1f)
            .scaleY(1f)
            .rotation(0f)
            .setDuration(360L)
            .setInterpolator(OvershootInterpolator(1.8f))
            .start()
        handler.postDelayed({
            happyMode = false
            invalidate()
        }, 1400L)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val s = minOf(w, h)
        val d = resources.displayMetrics.density
        val bobY = sin(floatPhase.toDouble()).toFloat() * (2.2f * d)

        canvas.save()
        canvas.translate((w - s) / 2f, (h - s) / 2f + bobY)

        val outlineCol = Color.parseColor("#1A2438")
        val blueMain = Color.parseColor("#0096E6")
        val blueHighlight = Color.parseColor("#38BDF8")
        val redNose = Color.parseColor("#E11D48")
        val goldBell = Color.parseColor("#FBBF24")
        val lineW = (1.6f * d).coerceAtLeast(1.8f)

        val cx = s * 0.50f
        val headCy = s * 0.49f
        val headR = s * 0.37f

        // Soft ambient drop shadow behind head
        fillPaint.color = Color.parseColor("#240096E6")
        canvas.drawCircle(cx, headCy + s * 0.03f, headR * 1.04f, fillPaint)

        // 1. Blue head sphere with subtle top-left sheen
        fillPaint.shader = RadialGradient(
            cx - headR * 0.35f, headCy - headR * 0.38f, headR * 1.35f,
            intArrayOf(blueHighlight, blueMain, Color.parseColor("#0284C7")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, headCy, headR, fillPaint)
        fillPaint.shader = null

        strokePaint.color = outlineCol
        strokePaint.strokeWidth = lineW
        canvas.drawCircle(cx, headCy, headR, strokePaint)

        // 2. White inner face mask
        val faceRx = headR * 0.84f
        val faceRy = headR * 0.77f
        val faceCy = headCy + headR * 0.14f
        rectF.set(cx - faceRx, faceCy - faceRy, cx + faceRx, faceCy + faceRy)
        fillPaint.color = Color.WHITE
        canvas.drawOval(rectF, fillPaint)
        strokePaint.strokeWidth = lineW * 0.88f
        canvas.drawOval(rectF, strokePaint)

        // 3. Expressive oval eyes (blink smoothly or curve into happy arcs on tap!)
        val eyeRx = headR * 0.21f
        val eyeRy = headR * 0.26f
        val eyeY = headCy - headR * 0.26f
        val leftEyeX = cx - eyeRx * 0.96f
        val rightEyeX = cx + eyeRx * 0.96f

        for (ex in floatArrayOf(leftEyeX, rightEyeX)) {
            rectF.set(ex - eyeRx, eyeY - eyeRy, ex + eyeRx, eyeY + eyeRy)
            fillPaint.color = Color.WHITE
            canvas.drawOval(rectF, fillPaint)
            strokePaint.strokeWidth = lineW * 0.85f
            canvas.drawOval(rectF, strokePaint)
        }

        if (happyMode || blinkProgress > 0.55f) {
            // Cute smiling/blinking arcs
            strokePaint.strokeWidth = lineW * 1.0f
            for (ex in floatArrayOf(leftEyeX, rightEyeX)) {
                val rArc = eyeRx * 0.55f
                rectF.set(ex - rArc, eyeY - rArc * 0.5f, ex + rArc, eyeY + rArc * 0.9f)
                canvas.drawArc(rectF, 200f, 140f, false, strokePaint)
            }
        } else {
            val openScale = (1f - blinkProgress * 0.85f).coerceIn(0.15f, 1f)
            val pupR = eyeRx * 0.38f
            val lPupX = leftEyeX + eyeRx * 0.26f
            val rPupX = rightEyeX - eyeRx * 0.26f
            val pupY = eyeY + eyeRy * 0.08f
            for (px in floatArrayOf(lPupX, rPupX)) {
                rectF.set(px - pupR, pupY - pupR * 1.15f * openScale, px + pupR, pupY + pupR * 1.15f * openScale)
                fillPaint.color = outlineCol
                canvas.drawOval(rectF, fillPaint)
                fillPaint.color = Color.WHITE
                canvas.drawCircle(px - pupR * 0.25f, pupY - pupR * 0.35f * openScale, pupR * 0.32f, fillPaint)
            }
        }

        // 4. Glossy red nose + philtrum vertical line + warm smile
        val noseY = headCy - headR * 0.02f
        val noseR = headR * 0.145f
        fillPaint.color = redNose
        canvas.drawCircle(cx, noseY, noseR, fillPaint)
        strokePaint.strokeWidth = lineW * 0.82f
        canvas.drawCircle(cx, noseY, noseR, strokePaint)
        // Nose specular highlight
        fillPaint.color = Color.WHITE
        canvas.drawCircle(cx - noseR * 0.32f, noseY - noseR * 0.30f, noseR * 0.28f, fillPaint)

        // Vertical mouth line
        val mouthMidY = headCy + headR * 0.38f
        canvas.drawLine(cx, noseY + noseR, cx, mouthMidY, strokePaint)

        // Friendly smile arc
        val smileRx = headR * 0.50f
        rectF.set(cx - smileRx, headCy + headR * 0.02f, cx + smileRx, headCy + headR * 0.44f)
        canvas.drawArc(rectF, 18f, 144f, false, strokePaint)

        // 5. Three crisp symmetrical whiskers per side
        strokePaint.strokeWidth = lineW * 0.78f
        val wIn = headR * 0.22f
        val wOut = headR * 0.68f
        val wyMid = headCy + headR * 0.16f
        // Left whiskers
        canvas.drawLine(cx - wIn, wyMid - headR * 0.09f, cx - wOut, wyMid - headR * 0.18f, strokePaint)
        canvas.drawLine(cx - wIn, wyMid, cx - wOut * 1.02f, wyMid, strokePaint)
        canvas.drawLine(cx - wIn, wyMid + headR * 0.09f, cx - wOut, wyMid + headR * 0.18f, strokePaint)
        // Right whiskers
        canvas.drawLine(cx + wIn, wyMid - headR * 0.09f, cx + wOut, wyMid - headR * 0.18f, strokePaint)
        canvas.drawLine(cx + wIn, wyMid, cx + wOut * 1.02f, wyMid, strokePaint)
        canvas.drawLine(cx + wIn, wyMid + headR * 0.09f, cx + wOut, wyMid + headR * 0.18f, strokePaint)

        // 6. Red collar band at bottom of head
        val collarY = headCy + headR * 0.82f
        val collarHalfW = headR * 0.60f
        val collarH = headR * 0.17f
        rectF.set(cx - collarHalfW, collarY - collarH * 0.5f, cx + collarHalfW, collarY + collarH * 0.5f)
        fillPaint.color = redNose
        canvas.drawRoundRect(rectF, collarH * 0.5f, collarH * 0.5f, fillPaint)
        strokePaint.strokeWidth = lineW * 0.85f
        canvas.drawRoundRect(rectF, collarH * 0.5f, collarH * 0.5f, strokePaint)

        // 7. Golden bell with groove & specular gleam
        val bellR = headR * 0.16f
        val bellCy = collarY + collarH * 0.45f
        fillPaint.color = goldBell
        canvas.drawCircle(cx, bellCy, bellR, fillPaint)
        strokePaint.strokeWidth = lineW * 0.8f
        canvas.drawCircle(cx, bellCy, bellR, strokePaint)
        canvas.drawLine(cx - bellR * 0.85f, bellCy - bellR * 0.15f, cx + bellR * 0.85f, bellCy - bellR * 0.15f, strokePaint)
        fillPaint.color = outlineCol
        canvas.drawCircle(cx, bellCy + bellR * 0.28f, bellR * 0.22f, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(cx - bellR * 0.32f, bellCy - bellR * 0.45f, bellR * 0.20f, fillPaint)

        // 8. Cute little white paws peeking on left & right of collar (resting on the frame!)
        val pawR = headR * 0.16f
        val pawY = collarY + collarH * 0.35f
        for (px in floatArrayOf(cx - collarHalfW * 0.92f, cx + collarHalfW * 0.92f)) {
            fillPaint.color = Color.WHITE
            canvas.drawCircle(px, pawY, pawR, fillPaint)
            strokePaint.strokeWidth = lineW * 0.85f
            canvas.drawCircle(px, pawY, pawR, strokePaint)
        }

        canvas.restore()
    }
}
