package com.miiuuu.miuse.ui.tabs

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.*
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.data.SlotAccount
import com.miiuuu.miuse.miusetalk.MiuseTalkActivity
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.*
import com.miiuuu.miuse.ui.theme.Lang
import com.miiuuu.miuse.ui.theme.ThemeColors
import com.miiuuu.miuse.ui.theme.ThemeEngine

object MonitorTabView {

    interface Host {
        var chartMode: Int
        fun requestRerender()
        fun openQuickNoteDialog()
    }

    fun build(context: Context, parent: LinearLayout, host: Host) {
        val d = context.resources.displayMetrics.density
        val c = ThemeEngine.colors(context)
        val s = AppStore.getSettings(context)
        val isEn = Lang.isEn(context)
        val slots = AppStore.getSlots(context)
        val weekSessions = AppStore.getWeeklyStats(context)
        val weekPrompts = AppStore.getWeeklyPromptStats(context)
        val weekSum = weekSessions.sum()
        val promptWeekSum = weekPrompts.sum()
        val approveCount = AppStore.getAutoApproveLogs(context).size

        // Top Bar
        val topHdr = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val titleCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        titleCol.addView(TextView(context).apply { text = "Monitor"; textSize = 26f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        titleCol.addView(TextView(context).apply {
            text = Lang.t(context, "Telemetri kuota mingguan & kontrol AI", "Weekly quota telemetry & AI controls")
            textSize = 12f; setTextColor(c.textSecondary)
        })
        topHdr.addView(titleCol)
        topHdr.addView(UiKit.pillButton(context, "Sync", MiuseIcon.REFRESH, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, radiusDp = 16f, heightDp = 38, textSizeSp = 12f) {
            val warm = AppStore.getSlots(context).filter { it.isWarm }
            if (warm.isEmpty()) Toast.makeText(context, "Buka minimal 1 akun dulu untuk sinkron token.", Toast.LENGTH_SHORT).show()
            else {
                SlotLauncher.triggerUsageSync(context, 0)
                Toast.makeText(context, "Menyinkronkan token ${warm.size} akun hangat...", Toast.LENGTH_SHORT).show()
            }
        })
        parent.addView(topHdr)

        // 1. DARK TELEMETRY HERO CARD (Circular Gauge + 3 KPI Pillars)
        val syncedSlots = slots.filter { it.weeklyTokenPercent >= 0 }
        val avgLeftPct = if (syncedSlots.isNotEmpty()) syncedSlots.map { it.weeklyTokenPercent }.average().toInt() else -1
        val lowTokenCount = syncedSlots.count { it.weeklyTokenPercent < 25 }
        val todayPrompts = slots.sumOf { it.promptCountToday }
        val totalPrompts = maxOf(AppStore.getTotalPrompts(context), slots.sumOf { it.promptCountTotal })

        val heroCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.heroGradientCard(c, 24f, d)
            elevation = 5 * d
            setPadding((18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val heroRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heroRow.addView(CircularTokenRingView(
            context = context,
            percent = avgLeftPct,
            ringColor = if (avgLeftPct in 0..24) Color.parseColor("#F87171") else Color.parseColor("#38BDF8"),
            trackColor = Color.parseColor("#28FFFFFF"),
            textColor = c.heroText,
            strokeDp = 5.5f,
            labelTextSizeSp = 14f
        ).apply { layoutParams = LinearLayout.LayoutParams((68 * d).toInt(), (68 * d).toInt()).apply { marginEnd = (16 * d).toInt() } })

        val kpiRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        fun kpi(valTxt: String, lblTxt: String) = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply { text = valTxt; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(c.heroText); gravity = Gravity.CENTER })
            addView(TextView(context).apply { text = lblTxt; textSize = 10.5f; setTextColor(c.heroSubText); gravity = Gravity.CENTER; maxLines = 1 })
        }
        kpiRow.addView(kpi("$todayPrompts", "Hari Ini"))
        kpiRow.addView(kpi("$approveCount", "Approve"))
        kpiRow.addView(kpi("$lowTokenCount", "Kritis"))
        heroRow.addView(kpiRow)
        heroCard.addView(heroRow)

        heroCard.addView(TextView(context).apply {
            text = "Total: $totalPrompts prompt · $weekSum sesi minggu ini · ${syncedSlots.size}/${slots.size} akun tersinkron"
            textSize = 11f
            setTextColor(c.heroSubText)
            setPadding(0, (12 * d).toInt(), 0, 0)
        })
        parent.addView(heroCard)

        // 2. ANIMATED 7-DAY ACTIVITY CHART CARD
        val chartCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val chartHdr = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, (14 * d).toInt()) }
        chartHdr.addView(TextView(context).apply {
            text = Lang.t(context, "Aktivitas 7 Hari ($promptWeekSum)", "7-Day Activity ($promptWeekSum)")
            textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        fun chartPill(label: String, mode: Int) = TextView(context).apply {
            val active = host.chartMode == mode
            text = label; textSize = 11f; setTypeface(null, Typeface.BOLD)
            setTextColor(if (active) c.primaryPillText else c.textSecondary); gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(if (active) c.primaryPill else c.cardBg, c.cardStroke, 12f, d)
            setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
            setOnClickListener {
                UiKit.haptic(this)
                host.chartMode = mode
                host.requestRerender()
            }
        }
        chartHdr.addView(chartPill("Sesi", 0))
        chartHdr.addView(chartPill("Prompt", 1))
        chartCard.addView(chartHdr)

        val activeData = if (host.chartMode == 0) weekSessions else weekPrompts
        val maxVal = (activeData.maxOrNull() ?: 1).coerceAtLeast(1)
        val barRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM; layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
        val labels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val barTint = if (host.chartMode == 0) c.accent else Color.parseColor("#059669")
        activeData.forEachIndexed { idx, count ->
            val bCol = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            bCol.addView(TextView(context).apply { text = "$count"; textSize = 10.5f; gravity = Gravity.CENTER; setTextColor(c.textSecondary); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
            val barH = if (count == 0) (4 * d).toInt() else ((count.toFloat() / maxVal) * 52 * d).toInt().coerceAtLeast((10 * d).toInt())
            val barView = View(context).apply {
                background = ThemeEngine.pillDrawable(if (count > 0) barTint else c.cardStroke, Color.TRANSPARENT, 6f, d)
                layoutParams = LinearLayout.LayoutParams((16 * d).toInt(), barH).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = (4 * d).toInt(); bottomMargin = (6 * d).toInt() }
                pivotY = barH.toFloat()
                scaleY = 0.05f
            }
            barView.animate().scaleY(1f).setStartDelay((idx * 35L)).setDuration(380L).setInterpolator(DecelerateInterpolator(2f)).start()
            bCol.addView(barView)
            bCol.addView(TextView(context).apply { text = labels[idx]; textSize = 11f; gravity = Gravity.CENTER; setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
            barRow.addView(bCol)
        }
        chartCard.addView(barRow)
        parent.addView(chartCard)

        // 3. 2x2 BENTO QUICK-TOOLS GRID (Compact & Modern!)
        val toolsGrid = GridLayout(context).apply {
            columnCount = 2
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        fun addBentoTool(title: String, sub: String, icon: MiuseIcon, tint: Int, onClick: () -> Unit) {
            val soft = Color.argb(if (c.isDark) 42 else 22, Color.red(tint), Color.green(tint), Color.blue(tint))
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((14 * d).toInt(), (13 * d).toInt(), (14 * d).toInt(), (13 * d).toInt())
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt())
                }
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    onClick()
                }
            }
            tile.addView(FrameLayout(context).apply {
                background = ThemeEngine.pillDrawable(soft, Color.TRANSPARENT, 11f, d)
                layoutParams = LinearLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt())
                addView(MiuseIconView(context, icon, tint, strokeDp = 1.9f).apply {
                    layoutParams = FrameLayout.LayoutParams((17 * d).toInt(), (17 * d).toInt()).apply { gravity = Gravity.CENTER }
                })
            })
            tile.addView(TextView(context).apply { text = title; textSize = 13.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); setPadding(0, (9 * d).toInt(), 0, (2 * d).toInt()); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            tile.addView(TextView(context).apply { text = sub; textSize = 11f; setTextColor(c.textSecondary); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
            toolsGrid.addView(tile)
        }

        val schedCount = AppStore.getScheduledTasks(context).count { it.enabled }
        addBentoTool("Otomasi & Cron", "$schedCount jadwal aktif", MiuseIcon.CALENDAR, Color.parseColor("#059669")) {
            context.startActivity(Intent(context, AutomationActivity::class.java))
        }
        val promptCount = AppStore.getPromptTemplates(context).size
        addBentoTool("Pustaka Prompt", "$promptCount template siap", MiuseIcon.SPARKLE, Color.parseColor("#D97706")) {
            context.startActivity(Intent(context, PromptVaultActivity::class.java))
        }
        val totalMembers = AppStore.getRoomMembers(context, "general").count { it.enabled }
        addBentoTool("Anggota Tim", "$totalMembers aktif · ∞ Balas", MiuseIcon.CHAT, c.accent) {
            context.startActivity(Intent(context, MiuseTalkActivity::class.java).putExtra("open_subtab", 1))
        }
        addBentoTool("Catatan Cepat", "Lintas semua slot", MiuseIcon.BOOKMARK, Color.parseColor("#E11D48")) {
            host.openQuickNoteDialog()
        }
        parent.addView(toolsGrid)

        // 4. PER-ACCOUNT TELEMETRY LIST
        parent.addView(TextView(context).apply {
            text = Lang.t(context, "KUOTA MINGGUAN PER AKUN", "PER-ACCOUNT WEEKLY QUOTA")
            textSize = 11f; letterSpacing = 0.14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textSecondary)
            setPadding((4 * d).toInt(), (2 * d).toInt(), 0, (8 * d).toInt())
        })
        if (slots.isEmpty()) {
            parent.addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((16 * d).toInt(), (18 * d).toInt(), (16 * d).toInt(), (18 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
                addView(TextView(context).apply { text = "Belum ada akun tertaut."; textSize = 13f; gravity = Gravity.CENTER; setTextColor(c.textSecondary) })
            })
        } else {
            slots.forEach { slot -> parent.addView(buildAccountTelemetryCard(context, slot, c, isEn)) }
        }

        // 5. CONTROLS CARD (Auto Approve, Browser Agent, Notifications, Downloads)
        parent.addView(TextView(context).apply {
            text = Lang.t(context, "KONTROL & LOG", "CONTROLS & LOGS")
            textSize = 11f; letterSpacing = 0.14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textSecondary)
            setPadding((4 * d).toInt(), (6 * d).toInt(), 0, (8 * d).toInt())
        })

        val ctrlCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (6 * d).toInt(), (16 * d).toInt(), (6 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        fun addRowNav(title: String, badge: String, onClick: () -> Unit) {
            val r = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (13 * d).toInt(), 0, (13 * d).toInt())
                isClickable = true
                setOnClickListener { UiKit.haptic(this); onClick() }
            }
            r.addView(TextView(context).apply { text = title; textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            r.addView(TextView(context).apply { text = badge; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.accent); setPadding(0, 0, (6 * d).toInt(), 0) })
            r.addView(MiuseIconView(context, MiuseIcon.CHEVRON_RIGHT, c.textSecondary, strokeDp = 1.8f).apply { layoutParams = LinearLayout.LayoutParams((16 * d).toInt(), (16 * d).toInt()) })
            ctrlCard.addView(r)
        }
        fun addDivider() = ctrlCard.addView(View(context).apply { setBackgroundColor(c.cardStroke); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (1 * d).toInt()) })
        fun addRowSwitch(title: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
            val r = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (11 * d).toInt(), 0, (11 * d).toInt()) }
            r.addView(TextView(context).apply { text = title; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (10 * d).toInt() } })
            r.addView(MiuseSwitch(context, checked, c.accent, Color.parseColor("#886A6288"), onToggle))
            ctrlCard.addView(r)
        }

        addRowNav("Mode Auto Approve", if (s.autoApproveMaster) "AKTIF (${approveCount}x)" else "MATI") {
            context.startActivity(Intent(context, AutoApproveSettingsActivity::class.java))
        }
        addDivider()
        addRowSwitch("Muse Browser Agent Otomatis", s.inAppBrowserAgentEnabled) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(inAppBrowserAgentEnabled = on))
        }
        addDivider()
        addRowSwitch("Buka Link Eksternal di Browser In-App", s.inAppBrowserAutoOpen) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(inAppBrowserAutoOpen = on))
        }
        addDivider()
        addRowSwitch("Notifikasi Pesan Baru Akun", s.notifyAccountMessage) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(notifyAccountMessage = on))
        }
        addDivider()
        addRowNav("Log Unduhan", "${AppStore.getDownloadLogs(context).size} file") {
            context.startActivity(Intent(context, DownloadLogActivity::class.java))
        }
        parent.addView(ctrlCard)
    }

    private fun buildAccountTelemetryCard(context: Context, slot: SlotAccount, c: ThemeColors, isEn: Boolean): LinearLayout {
        val d = context.resources.displayMetrics.density
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 20f, d)
            setPadding((14 * d).toInt(), (13 * d).toInt(), (14 * d).toInt(), (13 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (9 * d).toInt() }
        }
        val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(CircularTokenRingView(
            context = context,
            percent = slot.weeklyTokenPercent,
            ringColor = UiKit.tokenBarColor(slot.weeklyTokenPercent, c),
            trackColor = c.accentSoft,
            textColor = c.textPrimary,
            strokeDp = 3.8f,
            labelTextSizeSp = 10.5f
        ).apply { layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()).apply { marginEnd = (12 * d).toInt() } })

        val mid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        mid.addView(TextView(context).apply {
            text = slot.name + if (slot.planName != "—") " · ${slot.planName}" else ""
            textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary)
        })
        val resetTxt = if (slot.weeklyResetText != "—") "Reset ${slot.weeklyResetText} · " else ""
        mid.addView(TextView(context).apply {
            text = "${resetTxt}Prompt: ${slot.promptCountToday} hari ini · ${AppStore.formatRelativeTime(slot.lastActiveTs, isEn)}"
            textSize = 11f; setTextColor(c.textSecondary); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        top.addView(mid)
        card.addView(top)

        val foot = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (10 * d).toInt(), 0, 0) }
        foot.addView(TextView(context).apply {
            text = if (slot.isWarm) "● Hangat" else if (slot.isLoggedIn) "Login" else "Siap"
            textSize = 11f; setTypeface(null, Typeface.BOLD)
            setTextColor(if (slot.isWarm) Color.parseColor("#0D9488") else c.textSecondary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        foot.addView(TextView(context).apply {
            text = "Sync"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 12f, d)
            setPadding((11 * d).toInt(), (5 * d).toInt(), (11 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            setOnClickListener {
                UiKit.haptic(this)
                if (slot.isWarm) {
                    SlotLauncher.triggerUsageSync(context, slot.slotId)
                    Toast.makeText(context, "Sync token ${slot.name}...", Toast.LENGTH_SHORT).show()
                } else SlotLauncher.openSlot(context, slot.slotId, syncUsageNow = true)
            }
        })
        foot.addView(TextView(context).apply {
            text = "Browser"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.primaryPillText); gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.primaryPill, Color.TRANSPARENT, 12f, d)
            setPadding((12 * d).toInt(), (5 * d).toInt(), (12 * d).toInt(), (5 * d).toInt())
            setOnClickListener {
                UiKit.haptic(this)
                SlotLauncher.openSlot(context, slot.slotId, openBrowserUrl = slot.lastBrowserUrl.ifBlank { "https://pr.social" })
            }
        })
        card.addView(foot)
        return card
    }
}
