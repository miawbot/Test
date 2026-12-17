package com.miiuuu.miuse.ui.components

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

enum class MiuseIcon {
    PERSON, PULSE, CHIP, GEAR,
    BELL, PLAY, CHAT, PLUS,
    GLOBE, GRID, LIST, GALLERY,
    SUN, MOON, BATTERY, SHIELD_CHECK,
    CHEVRON_RIGHT, BACK, REFRESH, HOME,
    ARROW_UP, EYE, CLOSE_X, TRASH, INFO, CHECK, SEND, SPLIT, FORWARD, CLOCK,
    LOCK, FINGERPRINT, CALENDAR, BOOKMARK, SPARKLE, BACKUP, BROOM, EXPORT, BOLT, LAYERS
}

class MiuseIconView(
    context: Context,
    private val icon: MiuseIcon,
    private var tintColor: Int,
    private val strokeDp: Float = 1.8f
) : View(context) {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val path = Path()
    private val rectF = RectF()

    fun setTint(color: Int) {
        tintColor = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val s = minOf(w, h)
        val ox = (w - s) / 2f
        val oy = (h - s) / 2f
        val d = resources.displayMetrics.density

        strokePaint.color = tintColor
        strokePaint.strokeWidth = strokeDp * d
        fillPaint.color = tintColor
        path.reset()

        fun x(v: Float) = ox + v * s
        fun y(v: Float) = oy + v * s

        when (icon) {
            MiuseIcon.PERSON -> {
                canvas.drawCircle(x(0.50f), y(0.32f), s * 0.16f, strokePaint)
                rectF.set(x(0.20f), y(0.56f), x(0.80f), y(1.04f))
                canvas.drawArc(rectF, 195f, 150f, false, strokePaint)
            }
            MiuseIcon.PULSE -> {
                path.moveTo(x(0.10f), y(0.54f))
                path.lineTo(x(0.30f), y(0.54f))
                path.lineTo(x(0.42f), y(0.22f))
                path.lineTo(x(0.58f), y(0.78f))
                path.lineTo(x(0.70f), y(0.54f))
                path.lineTo(x(0.90f), y(0.54f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.CHIP -> {
                rectF.set(x(0.25f), y(0.25f), x(0.75f), y(0.75f))
                canvas.drawRoundRect(rectF, s * 0.10f, s * 0.10f, strokePaint)
                rectF.set(x(0.40f), y(0.40f), x(0.60f), y(0.60f))
                canvas.drawRoundRect(rectF, s * 0.04f, s * 0.04f, strokePaint)
                for (p in floatArrayOf(0.38f, 0.62f)) {
                    canvas.drawLine(x(p), y(0.12f), x(p), y(0.25f), strokePaint)
                    canvas.drawLine(x(p), y(0.75f), x(p), y(0.88f), strokePaint)
                    canvas.drawLine(x(0.12f), y(p), x(0.25f), y(p), strokePaint)
                    canvas.drawLine(x(0.75f), y(p), x(0.88f), y(p), strokePaint)
                }
            }
            MiuseIcon.GEAR -> {
                val cx = x(0.50f)
                val cy = y(0.50f)
                canvas.drawCircle(cx, cy, s * 0.14f, strokePaint)
                canvas.drawCircle(cx, cy, s * 0.28f, strokePaint)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    val x1 = cx + (s * 0.28f * cos(ang)).toFloat()
                    val y1 = cy + (s * 0.28f * sin(ang)).toFloat()
                    val x2 = cx + (s * 0.40f * cos(ang)).toFloat()
                    val y2 = cy + (s * 0.40f * sin(ang)).toFloat()
                    canvas.drawLine(x1, y1, x2, y2, strokePaint)
                }
            }
            MiuseIcon.BELL -> {
                path.moveTo(x(0.22f), y(0.70f))
                path.lineTo(x(0.78f), y(0.70f))
                path.quadTo(x(0.72f), y(0.62f), x(0.72f), y(0.44f))
                path.cubicTo(x(0.72f), y(0.20f), x(0.28f), y(0.20f), x(0.28f), y(0.44f))
                path.quadTo(x(0.28f), y(0.62f), x(0.22f), y(0.70f))
                canvas.drawPath(path, strokePaint)
                rectF.set(x(0.41f), y(0.72f), x(0.59f), y(0.86f))
                canvas.drawArc(rectF, 0f, 180f, false, strokePaint)
                canvas.drawLine(x(0.50f), y(0.14f), x(0.50f), y(0.22f), strokePaint)
            }
            MiuseIcon.PLAY -> {
                path.moveTo(x(0.28f), y(0.20f))
                path.lineTo(x(0.80f), y(0.50f))
                path.lineTo(x(0.28f), y(0.80f))
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            MiuseIcon.CHAT -> {
                rectF.set(x(0.14f), y(0.18f), x(0.86f), y(0.72f))
                canvas.drawRoundRect(rectF, s * 0.16f, s * 0.16f, strokePaint)
                path.moveTo(x(0.32f), y(0.72f))
                path.lineTo(x(0.24f), y(0.86f))
                path.lineTo(x(0.48f), y(0.72f))
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(x(0.36f), y(0.45f), s * 0.04f, fillPaint)
                canvas.drawCircle(x(0.50f), y(0.45f), s * 0.04f, fillPaint)
                canvas.drawCircle(x(0.64f), y(0.45f), s * 0.04f, fillPaint)
            }
            MiuseIcon.PLUS -> {
                canvas.drawLine(x(0.50f), y(0.22f), x(0.50f), y(0.78f), strokePaint)
                canvas.drawLine(x(0.22f), y(0.50f), x(0.78f), y(0.50f), strokePaint)
            }
            MiuseIcon.GLOBE -> {
                canvas.drawCircle(x(0.50f), y(0.50f), s * 0.36f, strokePaint)
                rectF.set(x(0.34f), y(0.14f), x(0.66f), y(0.86f))
                canvas.drawOval(rectF, strokePaint)
                canvas.drawLine(x(0.15f), y(0.50f), x(0.85f), y(0.50f), strokePaint)
            }
            MiuseIcon.GRID -> {
                val r = s * 0.06f
                rectF.set(x(0.16f), y(0.16f), x(0.44f), y(0.44f)); canvas.drawRoundRect(rectF, r, r, strokePaint)
                rectF.set(x(0.56f), y(0.16f), x(0.84f), y(0.44f)); canvas.drawRoundRect(rectF, r, r, strokePaint)
                rectF.set(x(0.16f), y(0.56f), x(0.44f), y(0.84f)); canvas.drawRoundRect(rectF, r, r, strokePaint)
                rectF.set(x(0.56f), y(0.56f), x(0.84f), y(0.84f)); canvas.drawRoundRect(rectF, r, r, strokePaint)
            }
            MiuseIcon.LIST -> {
                for (yy in floatArrayOf(0.26f, 0.50f, 0.74f)) {
                    canvas.drawCircle(x(0.20f), y(yy), s * 0.045f, fillPaint)
                    canvas.drawLine(x(0.34f), y(yy), x(0.84f), y(yy), strokePaint)
                }
            }
            MiuseIcon.GALLERY -> {
                rectF.set(x(0.14f), y(0.20f), x(0.86f), y(0.80f))
                canvas.drawRoundRect(rectF, s * 0.12f, s * 0.12f, strokePaint)
                canvas.drawCircle(x(0.34f), y(0.38f), s * 0.06f, fillPaint)
                path.moveTo(x(0.20f), y(0.74f))
                path.lineTo(x(0.44f), y(0.52f))
                path.lineTo(x(0.58f), y(0.64f))
                path.lineTo(x(0.72f), y(0.46f))
                path.lineTo(x(0.84f), y(0.74f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.SUN -> {
                val cx = x(0.50f); val cy = y(0.50f)
                canvas.drawCircle(cx, cy, s * 0.19f, strokePaint)
                for (i in 0 until 8) {
                    val ang = Math.toRadians(i * 45.0)
                    canvas.drawLine(
                        cx + (s * 0.28f * cos(ang)).toFloat(), cy + (s * 0.28f * sin(ang)).toFloat(),
                        cx + (s * 0.40f * cos(ang)).toFloat(), cy + (s * 0.40f * sin(ang)).toFloat(),
                        strokePaint
                    )
                }
            }
            MiuseIcon.MOON -> {
                rectF.set(x(0.20f), y(0.18f), x(0.82f), y(0.82f))
                path.addArc(rectF, 45f, 240f)
                path.quadTo(x(0.44f), y(0.48f), x(0.72f), y(0.72f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.BATTERY -> {
                rectF.set(x(0.28f), y(0.22f), x(0.72f), y(0.86f))
                canvas.drawRoundRect(rectF, s * 0.08f, s * 0.08f, strokePaint)
                canvas.drawLine(x(0.42f), y(0.14f), x(0.58f), y(0.14f), strokePaint)
                path.moveTo(x(0.54f), y(0.36f))
                path.lineTo(x(0.42f), y(0.54f))
                path.lineTo(x(0.54f), y(0.54f))
                path.lineTo(x(0.46f), y(0.72f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.SHIELD_CHECK -> {
                path.moveTo(x(0.50f), y(0.14f))
                path.lineTo(x(0.82f), y(0.26f))
                path.lineTo(x(0.80f), y(0.56f))
                path.quadTo(x(0.76f), y(0.76f), x(0.50f), y(0.88f))
                path.quadTo(x(0.24f), y(0.76f), x(0.20f), y(0.56f))
                path.lineTo(x(0.18f), y(0.26f))
                path.close()
                canvas.drawPath(path, strokePaint)
                path.reset()
                path.moveTo(x(0.36f), y(0.52f))
                path.lineTo(x(0.46f), y(0.62f))
                path.lineTo(x(0.65f), y(0.42f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.CHEVRON_RIGHT -> {
                path.moveTo(x(0.38f), y(0.24f))
                path.lineTo(x(0.64f), y(0.50f))
                path.lineTo(x(0.38f), y(0.76f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.BACK -> {
                path.moveTo(x(0.60f), y(0.24f))
                path.lineTo(x(0.34f), y(0.50f))
                path.lineTo(x(0.60f), y(0.76f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.REFRESH -> {
                rectF.set(x(0.20f), y(0.20f), x(0.80f), y(0.80f))
                canvas.drawArc(rectF, -45f, 290f, false, strokePaint)
                path.moveTo(x(0.72f), y(0.18f))
                path.lineTo(x(0.80f), y(0.34f))
                path.lineTo(x(0.62f), y(0.34f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.HOME -> {
                path.moveTo(x(0.76f), y(0.28f))
                path.lineTo(x(0.76f), y(0.56f))
                path.lineTo(x(0.24f), y(0.56f))
                canvas.drawPath(path, strokePaint)
                path.reset()
                path.moveTo(x(0.38f), y(0.42f))
                path.lineTo(x(0.24f), y(0.56f))
                path.lineTo(x(0.38f), y(0.70f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.ARROW_UP -> {
                canvas.drawLine(x(0.50f), y(0.78f), x(0.50f), y(0.22f), strokePaint)
                path.moveTo(x(0.30f), y(0.42f))
                path.lineTo(x(0.50f), y(0.22f))
                path.lineTo(x(0.70f), y(0.42f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.EYE -> {
                path.moveTo(x(0.12f), y(0.50f))
                path.quadTo(x(0.50f), y(0.16f), x(0.88f), y(0.50f))
                path.quadTo(x(0.50f), y(0.84f), x(0.12f), y(0.50f))
                canvas.drawPath(path, strokePaint)
                canvas.drawCircle(x(0.50f), y(0.50f), s * 0.12f, strokePaint)
            }
            MiuseIcon.CLOSE_X -> {
                canvas.drawLine(x(0.26f), y(0.26f), x(0.74f), y(0.74f), strokePaint)
                canvas.drawLine(x(0.74f), y(0.26f), x(0.26f), y(0.74f), strokePaint)
            }
            MiuseIcon.TRASH -> {
                canvas.drawLine(x(0.20f), y(0.28f), x(0.80f), y(0.28f), strokePaint)
                canvas.drawLine(x(0.38f), y(0.18f), x(0.62f), y(0.18f), strokePaint)
                path.moveTo(x(0.28f), y(0.28f))
                path.lineTo(x(0.32f), y(0.82f))
                path.lineTo(x(0.68f), y(0.82f))
                path.lineTo(x(0.72f), y(0.28f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.INFO -> {
                canvas.drawCircle(x(0.50f), y(0.50f), s * 0.36f, strokePaint)
                canvas.drawCircle(x(0.50f), y(0.34f), s * 0.04f, fillPaint)
                canvas.drawLine(x(0.50f), y(0.46f), x(0.50f), y(0.68f), strokePaint)
            }
            MiuseIcon.CHECK -> {
                path.moveTo(x(0.22f), y(0.52f))
                path.lineTo(x(0.42f), y(0.72f))
                path.lineTo(x(0.78f), y(0.30f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.SEND -> {
                path.moveTo(x(0.16f), y(0.24f))
                path.lineTo(x(0.86f), y(0.50f))
                path.lineTo(x(0.16f), y(0.76f))
                path.lineTo(x(0.30f), y(0.50f))
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            MiuseIcon.SPLIT -> {
                rectF.set(x(0.16f), y(0.16f), x(0.84f), y(0.84f))
                canvas.drawRoundRect(rectF, s * 0.12f, s * 0.12f, strokePaint)
                canvas.drawLine(x(0.16f), y(0.50f), x(0.84f), y(0.50f), strokePaint)
            }
            MiuseIcon.FORWARD -> {
                path.moveTo(x(0.40f), y(0.24f))
                path.lineTo(x(0.66f), y(0.50f))
                path.lineTo(x(0.40f), y(0.76f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.CLOCK -> {
                canvas.drawCircle(x(0.50f), y(0.50f), s * 0.36f, strokePaint)
                canvas.drawLine(x(0.50f), y(0.50f), x(0.50f), y(0.28f), strokePaint)
                canvas.drawLine(x(0.50f), y(0.50f), x(0.68f), y(0.56f), strokePaint)
            }
            MiuseIcon.LOCK -> {
                rectF.set(x(0.22f), y(0.46f), x(0.78f), y(0.86f))
                canvas.drawRoundRect(rectF, s * 0.12f, s * 0.12f, strokePaint)
                rectF.set(x(0.32f), y(0.16f), x(0.68f), y(0.60f))
                canvas.drawArc(rectF, 180f, 180f, false, strokePaint)
                canvas.drawCircle(x(0.50f), y(0.66f), s * 0.055f, fillPaint)
            }
            MiuseIcon.FINGERPRINT -> {
                rectF.set(x(0.20f), y(0.18f), x(0.80f), y(0.86f))
                canvas.drawArc(rectF, 195f, 150f, false, strokePaint)
                rectF.set(x(0.30f), y(0.28f), x(0.70f), y(0.82f))
                canvas.drawArc(rectF, 185f, 175f, false, strokePaint)
                rectF.set(x(0.40f), y(0.38f), x(0.60f), y(0.76f))
                canvas.drawArc(rectF, 180f, 190f, false, strokePaint)
                canvas.drawLine(x(0.50f), y(0.50f), x(0.50f), y(0.82f), strokePaint)
            }
            MiuseIcon.CALENDAR -> {
                rectF.set(x(0.16f), y(0.24f), x(0.84f), y(0.84f))
                canvas.drawRoundRect(rectF, s * 0.12f, s * 0.12f, strokePaint)
                canvas.drawLine(x(0.16f), y(0.42f), x(0.84f), y(0.42f), strokePaint)
                canvas.drawLine(x(0.34f), y(0.14f), x(0.34f), y(0.28f), strokePaint)
                canvas.drawLine(x(0.66f), y(0.14f), x(0.66f), y(0.28f), strokePaint)
                canvas.drawCircle(x(0.36f), y(0.58f), s * 0.04f, fillPaint)
                canvas.drawCircle(x(0.50f), y(0.58f), s * 0.04f, fillPaint)
                canvas.drawCircle(x(0.64f), y(0.58f), s * 0.04f, fillPaint)
            }
            MiuseIcon.BOOKMARK -> {
                path.moveTo(x(0.26f), y(0.18f))
                path.lineTo(x(0.74f), y(0.18f))
                path.lineTo(x(0.74f), y(0.84f))
                path.lineTo(x(0.50f), y(0.66f))
                path.lineTo(x(0.26f), y(0.84f))
                path.close()
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.SPARKLE -> {
                path.moveTo(x(0.50f), y(0.12f))
                path.quadTo(x(0.52f), y(0.48f), x(0.88f), y(0.50f))
                path.quadTo(x(0.52f), y(0.52f), x(0.50f), y(0.88f))
                path.quadTo(x(0.48f), y(0.52f), x(0.12f), y(0.50f))
                path.quadTo(x(0.48f), y(0.48f), x(0.50f), y(0.12f))
                path.close()
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.BACKUP -> {
                rectF.set(x(0.20f), y(0.18f), x(0.80f), y(0.40f))
                canvas.drawOval(rectF, strokePaint)
                canvas.drawLine(x(0.20f), y(0.29f), x(0.20f), y(0.72f), strokePaint)
                canvas.drawLine(x(0.80f), y(0.29f), x(0.80f), y(0.72f), strokePaint)
                rectF.set(x(0.20f), y(0.60f), x(0.80f), y(0.82f))
                canvas.drawArc(rectF, 0f, 180f, false, strokePaint)
                rectF.set(x(0.20f), y(0.40f), x(0.80f), y(0.60f))
                canvas.drawArc(rectF, 0f, 180f, false, strokePaint)
            }
            MiuseIcon.BROOM -> {
                canvas.drawLine(x(0.72f), y(0.16f), x(0.38f), y(0.56f), strokePaint)
                path.moveTo(x(0.28f), y(0.48f))
                path.lineTo(x(0.54f), y(0.68f))
                path.lineTo(x(0.38f), y(0.86f))
                path.lineTo(x(0.14f), y(0.70f))
                path.close()
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.EXPORT -> {
                canvas.drawLine(x(0.50f), y(0.62f), x(0.50f), y(0.18f), strokePaint)
                path.moveTo(x(0.32f), y(0.34f))
                path.lineTo(x(0.50f), y(0.18f))
                path.lineTo(x(0.68f), y(0.34f))
                canvas.drawPath(path, strokePaint)
                path.reset()
                path.moveTo(x(0.20f), y(0.58f))
                path.lineTo(x(0.20f), y(0.82f))
                path.lineTo(x(0.80f), y(0.82f))
                path.lineTo(x(0.80f), y(0.58f))
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.BOLT -> {
                path.moveTo(x(0.56f), y(0.14f))
                path.lineTo(x(0.24f), y(0.54f))
                path.lineTo(x(0.50f), y(0.54f))
                path.lineTo(x(0.44f), y(0.86f))
                path.lineTo(x(0.76f), y(0.46f))
                path.lineTo(x(0.50f), y(0.46f))
                path.close()
                canvas.drawPath(path, strokePaint)
            }
            MiuseIcon.LAYERS -> {
                path.moveTo(x(0.50f), y(0.18f))
                path.lineTo(x(0.84f), y(0.36f))
                path.lineTo(x(0.50f), y(0.54f))
                path.lineTo(x(0.16f), y(0.36f))
                path.close()
                canvas.drawPath(path, strokePaint)
                path.reset()
                path.moveTo(x(0.16f), y(0.54f))
                path.lineTo(x(0.50f), y(0.72f))
                path.lineTo(x(0.84f), y(0.54f))
                canvas.drawPath(path, strokePaint)
                path.reset()
                path.moveTo(x(0.16f), y(0.68f))
                path.lineTo(x(0.50f), y(0.86f))
                path.lineTo(x(0.84f), y(0.68f))
                canvas.drawPath(path, strokePaint)
            }
        }
    }
}
