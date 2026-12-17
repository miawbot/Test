package com.miiuuu.miuse.ui.components

import android.animation.ObjectAnimator
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

object MotionKit {
    private val decel = DecelerateInterpolator(2.1f)
    private val spring = OvershootInterpolator(1.1f)

    /**
     * Smooth directional horizontal slide + crossfade when switching tabs.
     * direction > 0 slides in from right; direction < 0 slides in from left; 0 = subtle vertical float.
     */
    fun animateTabEntrance(view: View, direction: Int) {
        val d = view.resources.displayMetrics.density
        view.alpha = 0f
        if (direction != 0) {
            view.translationX = (direction * 26f * d)
            view.translationY = 0f
        } else {
            view.translationX = 0f
            view.translationY = 10f * d
        }
        view.animate()
            .alpha(1f)
            .translationX(0f)
            .translationY(0f)
            .setDuration(240L)
            .setInterpolator(decel)
            .start()
    }

    /**
     * Graceful staggered entrance for child cards inside a vertical container.
     * Capped at 240ms total delay so it always feels snappy and modern, never sluggish.
     */
    fun staggerChildren(container: ViewGroup, stepDelayMs: Long = 36L) {
        val d = container.resources.displayMetrics.density
        val count = container.childCount.coerceAtMost(10)
        for (i in 0 until count) {
            val child = container.getChildAt(i)
            child.alpha = 0f
            child.translationY = 14f * d
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay((i * stepDelayMs).coerceAtMost(240L))
                .setDuration(260L)
                .setInterpolator(decel)
                .start()
        }
    }

    /**
     * Soft spring pop-in for overlays and modal cards.
     */
    fun popIn(view: View) {
        view.alpha = 0f
        view.scaleX = 0.91f
        view.scaleY = 0.91f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(220L)
            .setInterpolator(spring)
            .start()
    }

    /**
     * Subtle horizontal shake for invalid PIN or error feedback.
     */
    fun shake(view: View) {
        val d = view.resources.displayMetrics.density
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -8f * d, 8f * d, -6f * d, 6f * d, -3f * d, 0f).apply {
            duration = 320L
            start()
        }
    }
}
