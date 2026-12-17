package com.miiuuu.miuse.ui.tabs

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.LivePulseDotView
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseIconView
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.Lang
import com.miiuuu.miuse.ui.theme.ThemeEngine

object SesiTabView {
    fun build(context: Context, parent: LinearLayout, onRefresh: () -> Unit) {
        val d = context.resources.displayMetrics.density
        val c = ThemeEngine.colors(context)
        val slots = AppStore.getSlots(context)
        val warmSlots = slots.filter { it.isWarm }

        parent.addView(TextView(context).apply { text = Lang.t(context, "Sesi", "Sessions"); textSize = 26f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        parent.addView(TextView(context).apply { text = Lang.t(context, "Proses WebView terisolasi & penyimpanan cookie lokal", "Isolated WebView processes & local cookie vault"); textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (2 * d).toInt(), 0, (14 * d).toInt()) })

        // Dark Status Hero Banner
        val heroCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.heroGradientCard(c, 22f, d)
            elevation = 4 * d
            setPadding((18 * d).toInt(), (16 * d).toInt(), (18 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val hLeft = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        hLeft.addView(TextView(context).apply { text = "${warmSlots.size} WebView Aktif di RAM"; textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(c.heroText) })
        hLeft.addView(TextView(context).apply { text = "Menutup tab RAM atau membersihkan cache tidak menghapus cookie login."; textSize = 11.5f; setTextColor(c.heroSubText); setPadding(0, (3 * d).toInt(), 0, 0) })
        heroCard.addView(hLeft)

        val livePill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.pillDrawable(Color.parseColor("#24FFFFFF"), Color.parseColor("#33FFFFFF"), 14f, d)
            setPadding((10 * d).toInt(), (5 * d).toInt(), (11 * d).toInt(), (5 * d).toInt())
        }
        livePill.addView(LivePulseDotView(context, Color.parseColor("#34D399")).apply {
            layoutParams = LinearLayout.LayoutParams((11 * d).toInt(), (11 * d).toInt()).apply { marginEnd = (5 * d).toInt() }
        })
        livePill.addView(TextView(context).apply { text = "LIVE"; textSize = 10.5f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        heroCard.addView(livePill)
        parent.addView(heroCard)

        // Warm RAM List
        val ramCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (16 * d).toInt() }
        }
        ramCard.addView(TextView(context).apply { text = "Tab Hangat Berjalan"; textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); setPadding(0, 0, 0, (6 * d).toInt()) })
        if (warmSlots.isEmpty()) {
            ramCard.addView(TextView(context).apply { text = "Tidak ada tab yang sedang hangat di RAM."; textSize = 12.5f; setTextColor(c.textSecondary) })
        } else {
            warmSlots.forEach { slot ->
                val r = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt()) }
                r.addView(TextView(context).apply { text = "●  ${slot.name}"; textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                r.addView(TextView(context).apply {
                    text = "Cache"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(c.accent); gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(c.accentSoft, Color.TRANSPARENT, 12f, d)
                    setPadding((11 * d).toInt(), (6 * d).toInt(), (11 * d).toInt(), (6 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                    setOnClickListener {
                        UiKit.haptic(this)
                        SlotLauncher.clearSlotCache(context, slot.slotId)
                        Toast.makeText(context, "Cache ${slot.name} dibersihkan!", Toast.LENGTH_SHORT).show()
                    }
                })
                r.addView(TextView(context).apply {
                    text = "Tutup"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#DC2626")); gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(Color.parseColor("#18DC2626"), Color.parseColor("#44DC2626"), 12f, d)
                    setPadding((12 * d).toInt(), (6 * d).toInt(), (12 * d).toInt(), (6 * d).toInt())
                    setOnClickListener {
                        UiKit.haptic(this)
                        SlotLauncher.killSlotRam(context, slot.slotId)
                        AppStore.updateSlot(context, slot.slotId) { it.copy(isWarm = false) }
                        onRefresh()
                    }
                })
                ramCard.addView(r)
            }
        }
        parent.addView(ramCard)

        // Cookie Vault
        val ckHdr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding((2 * d).toInt(), 0, (2 * d).toInt(), (10 * d).toInt()) }
        ckHdr.addView(TextView(context).apply { text = Lang.t(context, "COOKIE LOGIN TERSIMPAN", "SAVED LOGIN COOKIES"); textSize = 11f; letterSpacing = 0.14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textSecondary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        ckHdr.addView(TextView(context).apply { text = "${slots.size} profil"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.accent) })
        parent.addView(ckHdr)

        if (slots.isEmpty()) {
            parent.addView(TextView(context).apply { text = "Belum ada akun tertaut."; textSize = 13f; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); setTextColor(c.textSecondary); setPadding(0, (20 * d).toInt(), 0, 0) })
        } else {
            slots.forEach { slot ->
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    background = ThemeEngine.glassCard(c, 18f, d)
                    setPadding((14 * d).toInt(), (13 * d).toInt(), (14 * d).toInt(), (13 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (8 * d).toInt() }
                    isClickable = true
                    UiKit.addPressAnimation(this)
                    setOnClickListener { UiKit.haptic(this); SlotLauncher.openSlot(context, slot.slotId) }
                }
                val info = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
                info.addView(TextView(context).apply { text = slot.name; textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
                info.addView(TextView(context).apply {
                    text = if (slot.lastCookies.isNotBlank()) "Cookie aktif lokal (${slot.lastCookies.length} byte)" else "Belum login"
                    textSize = 12f; setTextColor(if (slot.lastCookies.isNotBlank()) Color.parseColor("#0D9488") else c.textSecondary)
                })
                card.addView(info)
                card.addView(MiuseIconView(context, MiuseIcon.CHEVRON_RIGHT, c.textSecondary, strokeDp = 1.8f).apply { layoutParams = LinearLayout.LayoutParams((18 * d).toInt(), (18 * d).toInt()) })
                parent.addView(card)
            }
        }
    }
}
