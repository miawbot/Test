package com.miiuuu.miuse.ui.components

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.miiuuu.miuse.ui.theme.Lang
import com.miiuuu.miuse.ui.theme.ThemeColors
import com.miiuuu.miuse.ui.theme.ThemeEngine

/**
 * Precision fixed-height (64dp) modern capsule dock with a smooth spring-gliding
 * active pill (fixed 52dp height — mathematically impossible to stretch vertically!).
 */
class FloatingDockNav(
    context: Context,
    private val onSelectTab: (Int) -> Unit
) : FrameLayout(context) {

    private val dockHeightPx: Int
    private val pillHeightPx: Int
    private val padPx: Int

    private val indicatorPill: View
    private val row: LinearLayout
    private val iconViews = mutableListOf<MiuseIconView>()
    private val labelViews = mutableListOf<TextView>()
    private var sesiBadge: TextView? = null

    private var selectedIndex = 0
    private var hasPositionedOnce = false

    init {
        val d = resources.displayMetrics.density
        padPx = (6 * d).toInt()
        dockHeightPx = (64 * d).toInt()
        pillHeightPx = dockHeightPx - padPx * 2

        setPadding(padPx, padPx, padPx, padPx)
        elevation = 10 * d
        minimumHeight = dockHeightPx

        // Explicit pixel height (pillHeightPx) — NEVER LayoutParams.MATCH_PARENT!
        indicatorPill = View(context).apply {
            layoutParams = FrameLayout.LayoutParams((72 * d).toInt(), pillHeightPx).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            }
        }
        addView(indicatorPill)

        row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, pillHeightPx)
        }
        addView(row)

        val defs = listOf(
            MiuseIcon.PERSON,
            MiuseIcon.PULSE,
            MiuseIcon.CHIP,
            MiuseIcon.GEAR
        )
        defs.forEachIndexed { idx, icon ->
            val btn = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, pillHeightPx, 1f)
                isClickable = true
                setOnClickListener {
                    UiKit.haptic(this)
                    if (idx != selectedIndex) {
                        select(idx, animated = true)
                        onSelectTab(idx)
                    }
                }
            }

            val iconHolder = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams((36 * d).toInt(), (24 * d).toInt()).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
            }
            val iv = MiuseIconView(context, icon, Color.BLACK, strokeDp = 1.85f).apply {
                layoutParams = FrameLayout.LayoutParams((19 * d).toInt(), (19 * d).toInt()).apply { gravity = Gravity.CENTER }
            }
            iconHolder.addView(iv)
            iconViews.add(iv)

            if (idx == 2) {
                val badge = TextView(context).apply {
                    text = ""
                    textSize = 9.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    visibility = View.GONE
                    layoutParams = FrameLayout.LayoutParams((16 * d).toInt(), (16 * d).toInt()).apply {
                        gravity = Gravity.END or Gravity.TOP
                    }
                }
                iconHolder.addView(badge)
                sesiBadge = badge
            }
            btn.addView(iconHolder)

            val tv = TextView(context).apply {
                text = ""
                textSize = 10.5f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = (2 * d).toInt()
                }
            }
            btn.addView(tv)
            labelViews.add(tv)
            row.addView(btn)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Enforce exact fixed dock height at the MeasureSpec level as double safety!
        val exactH = MeasureSpec.makeMeasureSpec(dockHeightPx, MeasureSpec.EXACTLY)
        super.onMeasure(widthMeasureSpec, exactH)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0) positionIndicator(animated = false)
    }

    fun applyStyle(c: ThemeColors, warmCount: Int, currentIdx: Int, animateIndicator: Boolean = false) {
        val d = resources.displayMetrics.density
        selectedIndex = currentIdx.coerceIn(0, 3)

        background = ThemeEngine.pillDrawable(c.navBg, c.navStroke, 32f, d)
        indicatorPill.background = ThemeEngine.pillDrawable(c.primaryPill, Color.TRANSPARENT, 26f, d)

        val labels = listOf(
            Lang.t(context, "Ruang", "Space"),
            Lang.t(context, "Monitor", "Monitor"),
            Lang.t(context, "Sesi", "Sessions"),
            Lang.t(context, "Setelan", "Settings")
        )
        for (i in 0 until 4) {
            val active = i == selectedIndex
            iconViews[i].setTint(if (active) c.primaryPillText else c.textPrimary)
            labelViews[i].text = labels[i]
            labelViews[i].setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            labelViews[i].setTextColor(if (active) c.primaryPillText else c.textSecondary)
        }

        sesiBadge?.apply {
            if (warmCount > 0) {
                text = warmCount.toString()
                background = ThemeEngine.pillDrawable(c.accent, Color.TRANSPARENT, 8f, d)
                visibility = View.VISIBLE
            } else {
                visibility = View.GONE
            }
        }

        post { positionIndicator(animated = animateIndicator && hasPositionedOnce) }
    }

    fun select(idx: Int, animated: Boolean) {
        val c = ThemeEngine.colors(context)
        selectedIndex = idx.coerceIn(0, 3)
        for (i in 0 until 4) {
            val active = i == selectedIndex
            iconViews[i].setTint(if (active) c.primaryPillText else c.textPrimary)
            labelViews[i].setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            labelViews[i].setTextColor(if (active) c.primaryPillText else c.textSecondary)
            if (active) {
                iconViews[i].scaleX = 0.84f
                iconViews[i].scaleY = 0.84f
                iconViews[i].animate().scaleX(1f).scaleY(1f).setDuration(220L).setInterpolator(OvershootInterpolator(1.6f)).start()
            }
        }
        post { positionIndicator(animated = animated) }
    }

    private fun positionIndicator(animated: Boolean) {
        val innerW = width - paddingLeft - paddingRight
        if (innerW <= 0) return
        val tabW = innerW / 4f
        val lp = indicatorPill.layoutParams as FrameLayout.LayoutParams
        if (lp.width != tabW.toInt() || lp.height != pillHeightPx) {
            lp.width = tabW.toInt()
            lp.height = pillHeightPx
            indicatorPill.layoutParams = lp
        }
        val targetX = selectedIndex * tabW
        if (animated && hasPositionedOnce) {
            indicatorPill.animate()
                .translationX(targetX)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(0.8f))
                .start()
        } else {
            indicatorPill.translationX = targetX
            hasPositionedOnce = true
        }
    }
}
