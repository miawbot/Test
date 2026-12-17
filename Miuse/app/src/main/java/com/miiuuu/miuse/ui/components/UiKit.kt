package com.miiuuu.miuse.ui.components

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.ui.theme.ThemeColors
import com.miiuuu.miuse.ui.theme.ThemeEngine

/**
 * Custom pill switch with smooth animated thumb glide & color blend.
 */
class MiuseSwitch(
    context: Context,
    initialChecked: Boolean,
    private val activeTrack: Int,
    private val inactiveTrack: Int,
    private val onToggle: (Boolean) -> Unit
) : View(context) {

    var isChecked: Boolean = initialChecked
        private set

    private var thumbFraction: Float = if (initialChecked) 1f else 0f
    private var anim: ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rectF = RectF()

    init {
        val d = resources.displayMetrics.density
        layoutParams = LinearLayout.LayoutParams((48 * d).toInt(), (28 * d).toInt())
        isClickable = true
        setOnClickListener {
            UiKit.haptic(this)
            isChecked = !isChecked
            animateThumbTo(if (isChecked) 1f else 0f)
            onToggle(isChecked)
        }
    }

    private fun animateThumbTo(target: Float) {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(thumbFraction, target).apply {
            duration = 190L
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                thumbFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun blendColor(from: Int, to: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val a = (Color.alpha(from) * inv + Color.alpha(to) * ratio).toInt()
        val r = (Color.red(from) * inv + Color.red(to) * ratio).toInt()
        val g = (Color.green(from) * inv + Color.green(to) * ratio).toInt()
        val b = (Color.blue(from) * inv + Color.blue(to) * ratio).toInt()
        return Color.argb(a, r, g, b)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val r = h / 2f
        rectF.set(0f, 0f, w, h)
        paint.style = Paint.Style.FILL
        paint.color = blendColor(inactiveTrack, activeTrack, thumbFraction)
        canvas.drawRoundRect(rectF, r, r, paint)

        val pad = h * 0.14f
        val thumbR = (h - pad * 2f) / 2f
        val minX = pad + thumbR
        val maxX = w - pad - thumbR
        val cx = minX + (maxX - minX) * thumbFraction
        paint.color = Color.WHITE
        canvas.drawCircle(cx, h / 2f, thumbR, paint)
    }
}

/**
 * Smooth animated progress bar for weekly token quotas.
 */
class AnimatedTokenBar(
    context: Context,
    private val targetPercent: Int,
    private val fillColor: Int,
    private val trackColor: Int = Color.parseColor("#246C4CE6")
) : View(context) {

    private var animatedRatio = 0f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rectF = RectF()
    private var animator: ValueAnimator? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val target = if (targetPercent in 0..100) (targetPercent / 100f).coerceIn(0.04f, 1f) else 0f
        if (target <= 0f) {
            animatedRatio = 0f
            invalidate()
            return
        }
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, target).apply {
            duration = 520L
            interpolator = DecelerateInterpolator(2.2f)
            addUpdateListener {
                animatedRatio = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val r = h / 2f
        rectF.set(0f, 0f, w, h)
        paint.color = trackColor
        canvas.drawRoundRect(rectF, r, r, paint)

        if (animatedRatio > 0f) {
            rectF.set(0f, 0f, (w * animatedRatio).coerceAtLeast(h), h)
            paint.color = fillColor
            canvas.drawRoundRect(rectF, r, r, paint)
        }
    }
}

object UiKit {
    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    fun tokenBarColor(pct: Int, c: ThemeColors): Int = when {
        pct < 0 -> c.cardStroke
        pct < 25 -> Color.parseColor("#DC2626")
        pct < 55 -> Color.parseColor("#D97706")
        else -> Color.parseColor("#0D9488")
    }

    fun tokenProgressBar(context: Context, pct: Int, c: ThemeColors, heightDp: Int = 6): AnimatedTokenBar {
        val d = context.resources.displayMetrics.density
        return AnimatedTokenBar(context, pct, tokenBarColor(pct, c)).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (heightDp * d).toInt())
        }
    }

    fun haptic(view: View) {
        try {
            if (AppStore.getSettings(view.context).hapticEnabled) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        } catch (_: Throwable) {}
    }

    fun addPressAnimation(view: View) {
        view.setOnTouchListener { v, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.965f).scaleY(0.965f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(130).start()
            }
            false
        }
    }

    fun clipRounded(view: View, radiusDp: Float) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                val r = radiusDp * v.resources.displayMetrics.density
                outline.setRoundRect(0, 0, v.width, v.height, r)
            }
        }
    }

    fun pillButton(
        context: Context,
        label: String,
        icon: MiuseIcon? = null,
        fillColor: Int,
        strokeColor: Int = Color.TRANSPARENT,
        contentColor: Int,
        radiusDp: Float = 26f,
        heightDp: Int = 50,
        textSizeSp: Float = 14.5f,
        onClick: () -> Unit
    ): LinearLayout {
        val d = context.resources.displayMetrics.density
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(fillColor, strokeColor, radiusDp, d)
            minimumHeight = (heightDp * d).toInt()
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
            isClickable = true
            addPressAnimation(this)
            setOnClickListener {
                haptic(this)
                onClick()
            }

            if (icon != null) {
                addView(MiuseIconView(context, icon, contentColor, strokeDp = 1.8f).apply {
                    layoutParams = LinearLayout.LayoutParams((17 * d).toInt(), (17 * d).toInt()).apply {
                        marginEnd = (8 * d).toInt()
                    }
                })
            }
            addView(TextView(context).apply {
                text = label
                textSize = textSizeSp
                setTypeface(null, Typeface.BOLD)
                setTextColor(contentColor)
                gravity = Gravity.CENTER
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
        }
    }

    fun segmentedRow(
        context: Context,
        c: ThemeColors,
        leftLabel: String,
        leftIcon: MiuseIcon?,
        rightLabel: String,
        rightIcon: MiuseIcon?,
        leftSelected: Boolean,
        onPick: (Boolean) -> Unit
    ): LinearLayout {
        val d = context.resources.displayMetrics.density
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.pillDrawable(Color.TRANSPARENT, c.cardStroke, 24f, d)
            setPadding((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

            fun seg(label: String, icon: MiuseIcon?, active: Boolean, isLeft: Boolean): LinearLayout {
                val fg = if (active) c.primaryPillText else c.textPrimary
                return LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    background = if (active) ThemeEngine.pillDrawable(c.primaryPill, Color.TRANSPARENT, 20f, d) else null
                    setPadding((8 * d).toInt(), (11 * d).toInt(), (8 * d).toInt(), (11 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    isClickable = true
                    setOnClickListener {
                        haptic(this)
                        onPick(isLeft)
                    }

                    if (icon != null) {
                        addView(MiuseIconView(context, icon, fg, strokeDp = 1.6f).apply {
                            layoutParams = LinearLayout.LayoutParams((16 * d).toInt(), (16 * d).toInt()).apply {
                                marginEnd = (7 * d).toInt()
                            }
                        })
                    }
                    addView(TextView(context).apply {
                        text = label
                        textSize = 13.5f
                        setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                        setTextColor(fg)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    })
                }
            }

            addView(seg(leftLabel, leftIcon, leftSelected, true))
            addView(seg(rightLabel, rightIcon, !leftSelected, false))
        }
    }

    fun circleIconButton(
        context: Context,
        c: ThemeColors,
        icon: MiuseIcon,
        sizeDp: Int = 42,
        onClick: () -> Unit
    ): FrameLayout {
        val d = context.resources.displayMetrics.density
        return FrameLayout(context).apply {
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, sizeDp / 2f, d)
            layoutParams = LinearLayout.LayoutParams((sizeDp * d).toInt(), (sizeDp * d).toInt())
            isClickable = true
            addPressAnimation(this)
            setOnClickListener {
                haptic(this)
                onClick()
            }
            addView(MiuseIconView(context, icon, c.textPrimary, strokeDp = 1.9f).apply {
                layoutParams = FrameLayout.LayoutParams((20 * d).toInt(), (20 * d).toInt()).apply {
                    gravity = Gravity.CENTER
                }
            })
        }
    }
}
