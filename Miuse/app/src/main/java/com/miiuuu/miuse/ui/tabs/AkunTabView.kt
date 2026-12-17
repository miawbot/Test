package com.miiuuu.miuse.ui.tabs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.miiuuu.miuse.broadcast.BroadcastActivity
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.data.SlotAccount
import com.miiuuu.miuse.miusetalk.MiuseTalkActivity
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.*
import com.miiuuu.miuse.ui.theme.Lang
import com.miiuuu.miuse.ui.theme.ThemeColors
import com.miiuuu.miuse.ui.theme.ThemeEngine

object AkunTabView {

    interface Host {
        var searchQuery: String
        var filterMode: Int // 0=Semua, 1=Aktif, 2=Meta
        var sortMode: Int // 0=Baru dipakai, 1=Kuota terbanyak, 2=Nama A-Z
        val checkingQuotaIds: Set<Int>
        fun openAccountOnboarding()
        fun openBackupImport()
        fun openSlotOptionsDialog(slotId: Int, currentName: String)
        fun onLayoutToggled()
        fun onPrivacyToggled()
        fun onDoubleTapCheckQuota(slotId: Int)
    }

    private var doraemonTipIdx = 0
    private val tapHandler = Handler(Looper.getMainLooper())
    private var lastTapSlotId = -1
    private var lastTapTimeMs = 0L
    private var pendingSingleTap: Runnable? = null

    fun build(context: Context, parent: LinearLayout, host: Host) {
        val d = context.resources.displayMetrics.density
        val c = ThemeEngine.colors(context)
        val s = AppStore.getSettings(context)
        val isEn = Lang.isEn(context)
        val slots = AppStore.getSlots(context)
        val warmCount = slots.count { it.isWarm }
        val synced = slots.filter { it.weeklyTokenPercent >= 0 }
        val avgLeft = if (synced.isNotEmpty()) synced.map { it.weeklyTokenPercent }.average().toInt() else -1

        // ==================== 1. EDITORIAL TOP BAR (+ PRIVACY EYE + BELL) ====================
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (6 * d).toInt()
            }
        }

        val titleWrap = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val brandRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        brandRow.addView(TextView(context).apply {
            text = "Miuse"
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setTextColor(c.textPrimary)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (10 * d).toInt() }
        })

        val liveChip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.pillDrawable(if (warmCount > 0) c.badgeGreenBg else c.cardBg, c.cardStroke, 14f, d)
            setPadding((9 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
        }
        if (warmCount > 0) {
            liveChip.addView(LivePulseDotView(context, Color.parseColor("#10B981")).apply {
                layoutParams = LinearLayout.LayoutParams((11 * d).toInt(), (11 * d).toInt()).apply { marginEnd = (5 * d).toInt() }
            })
        }
        liveChip.addView(TextView(context).apply {
            text = if (warmCount > 0) "$warmCount Aktif" else "Siaga"
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (warmCount > 0) c.badgeGreenText else c.textSecondary)
        })
        brandRow.addView(liveChip)
        titleWrap.addView(brandRow)
        topBar.addView(titleWrap)

        // Privacy Eye Mask Toggle Button
        val eyeBtn = FrameLayout(context).apply {
            background = ThemeEngine.glassCard(c, 16f, d).apply {
                if (s.privacyMaskEnabled) setColor(c.accentSoft)
            }
            layoutParams = LinearLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt()).apply { marginEnd = (8 * d).toInt() }
            isClickable = true
            UiKit.addPressAnimation(this)
            setOnClickListener {
                UiKit.haptic(this)
                val next = !AppStore.getSettings(context).privacyMaskEnabled
                AppStore.saveSettings(context, AppStore.getSettings(context).copy(privacyMaskEnabled = next))
                Toast.makeText(context, if (next) "Mode Privasi: Nama & email disensor" else "Mode Privasi: Nonaktif", Toast.LENGTH_SHORT).show()
                host.onPrivacyToggled()
            }
            addView(MiuseIconView(context, MiuseIcon.EYE, if (s.privacyMaskEnabled) c.accent else c.textPrimary, strokeDp = 1.85f).apply {
                layoutParams = FrameLayout.LayoutParams((19 * d).toInt(), (19 * d).toInt()).apply { gravity = Gravity.CENTER }
            })
        }
        topBar.addView(eyeBtn)

        // Notification Bell Button
        val bellWrap = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt())
            isClickable = true
            UiKit.addPressAnimation(this)
            setOnClickListener {
                UiKit.haptic(this)
                context.startActivity(Intent(context, AnnouncementActivity::class.java))
            }
        }
        bellWrap.addView(FrameLayout(context).apply {
            background = ThemeEngine.glassCard(c, 16f, d)
            layoutParams = FrameLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt()).apply { gravity = Gravity.CENTER }
            addView(MiuseIconView(context, MiuseIcon.BELL, c.textPrimary, strokeDp = 1.85f).apply {
                layoutParams = FrameLayout.LayoutParams((19 * d).toInt(), (19 * d).toInt()).apply { gravity = Gravity.CENTER }
            })
        })
        bellWrap.addView(View(context).apply {
            background = ThemeEngine.pillDrawable(Color.parseColor("#E11D48"), Color.WHITE, 5f, d)
            layoutParams = FrameLayout.LayoutParams((9 * d).toInt(), (9 * d).toInt()).apply {
                gravity = Gravity.END or Gravity.TOP
                topMargin = (2 * d).toInt()
                marginEnd = (2 * d).toInt()
            }
        })
        topBar.addView(bellWrap)
        parent.addView(topBar)

        // ==================== 2. DEEP INK HERO BENTO + TOP-RIGHT PEEKING DORAEMON ====================
        val showMascot = s.showDoraemonMascot
        val heroFrame = FrameLayout(context).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (14 * d).toInt()
            }
        }

        val heroCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.heroGradientCard(c, 26f, d)
            elevation = 6 * d
            setPadding((18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt(), (16 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = if (showMascot) (26 * d).toInt() else (4 * d).toInt()
            }
        }

        val heroContent = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, if (showMascot) (62 * d).toInt() else 0, (14 * d).toInt())
        }

        val ringColor = if (avgLeft in 0..24) Color.parseColor("#F87171") else Color.parseColor("#38BDF8")
        heroContent.addView(CircularTokenRingView(
            context = context,
            percent = avgLeft,
            ringColor = ringColor,
            trackColor = Color.parseColor("#2AFFFFFF"),
            textColor = c.heroText,
            strokeDp = 5.2f,
            labelTextSizeSp = 13.5f
        ).apply {
            layoutParams = LinearLayout.LayoutParams((62 * d).toInt(), (62 * d).toInt()).apply { marginEnd = (14 * d).toInt() }
        })

        val heroMeta = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        heroMeta.addView(TextView(context).apply {
            text = Lang.t(context, "KAPASITAS ∞ UNLIMITED", "UNLIMITED CAPACITY")
            textSize = 9.5f
            letterSpacing = 0.16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.heroSubText)
        })
        heroMeta.addView(TextView(context).apply {
            text = if (slots.isEmpty()) Lang.t(context, "Tambahkan akun pertama", "Add your first account")
            else Lang.t(context, "${slots.size} Akun · ${AppStore.getTotalPrompts(context)} Prompt", "${slots.size} Accounts · ${AppStore.getTotalPrompts(context)} Prompts")
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.heroText)
            setPadding(0, (2 * d).toInt(), 0, (2 * d).toInt())
        })
        val aaCnt = AppStore.getAutoApproveLogs(context).size
        heroMeta.addView(TextView(context).apply {
            text = if (s.autoApproveMaster) "Auto Approve AKTIF ($aaCnt) · Ketuk 2x cek kuota" else "Auto Approve Nonaktif"
            textSize = 11f
            setTextColor(c.heroSubText)
        })
        heroContent.addView(heroMeta)
        heroCard.addView(heroContent)

        // Hero Action Row: + Tambah Akun | Sync | Impor
        val heroActions = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        fun heroChip(label: String, icon: MiuseIcon, filled: Boolean, weight: Float, onClick: () -> Unit): LinearLayout {
            val bg = if (filled) Color.WHITE else Color.parseColor("#1FFFFFFF")
            val fg = if (filled) Color.parseColor("#0F172A") else Color.WHITE
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(bg, Color.parseColor("#2AFFFFFF"), 15f, d)
                setPadding((10 * d).toInt(), (9 * d).toInt(), (10 * d).toInt(), (9 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight)
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    onClick()
                }
                addView(MiuseIconView(context, icon, fg, strokeDp = 1.9f).apply {
                    layoutParams = LinearLayout.LayoutParams((14 * d).toInt(), (14 * d).toInt()).apply { marginEnd = (5 * d).toInt() }
                })
                addView(TextView(context).apply {
                    text = label
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(fg)
                    maxLines = 1
                })
            }
        }
        heroActions.addView(heroChip("Tambah Akun", MiuseIcon.PLUS, filled = true, weight = 1.35f) {
            host.openAccountOnboarding()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = (7 * d).toInt() })
        heroActions.addView(heroChip("Sync", MiuseIcon.REFRESH, filled = false, weight = 0.85f) {
            val warm = AppStore.getSlots(context).filter { it.isWarm }
            if (warm.isEmpty()) Toast.makeText(context, "Ketuk 2x kartu akun untuk cek kuota langsung!", Toast.LENGTH_SHORT).show()
            else {
                SlotLauncher.triggerUsageSync(context, 0)
                Toast.makeText(context, "Menyinkronkan ${warm.size} akun hangat...", Toast.LENGTH_SHORT).show()
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = (7 * d).toInt() })
        heroActions.addView(heroChip("Impor", MiuseIcon.BACKUP, filled = false, weight = 0.85f) {
            host.openBackupImport()
        })
        heroCard.addView(heroActions)
        heroFrame.addView(heroCard)

        if (showMascot) {
            val doraSize = (74 * d).toInt()
            val doraemon = DoraemonMascotView(context).apply {
                elevation = 10 * d
                layoutParams = FrameLayout.LayoutParams(doraSize, doraSize).apply {
                    gravity = Gravity.END or Gravity.TOP
                    marginEnd = (10 * d).toInt()
                }
                setOnClickListener {
                    UiKit.haptic(this)
                    playHappyBounce()
                    val tips = listOf(
                        "Kapasitas akun sekarang UNLIMITED — tambah sebanyak yang kamu butuh!",
                        "Ketuk 2x kartu akun untuk langsung cek kuota tanpa buka chat!",
                        "Ketuk tombol mata di atas untuk menyensor nama & email saat direkam.",
                        "Coba Daftar OTP Native lewat tombol Tambah Akun!"
                    )
                    Toast.makeText(context, tips[doraemonTipIdx % tips.size], Toast.LENGTH_SHORT).show()
                    doraemonTipIdx++
                }
            }
            heroFrame.addView(doraemon)
        }
        parent.addView(heroFrame)

        // ==================== 3. 4-TILE COMMAND DOCK ====================
        val tileRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (14 * d).toInt()
            }
        }
        val tileDefs = listOf(
            Triple("Talk Tim", MiuseIcon.CHAT, "#0088E8"),
            Triple("Broadcast", MiuseIcon.PLAY, "#0F172A"),
            Triple("Otomasi", MiuseIcon.CALENDAR, "#059669"),
            Triple("Prompt", MiuseIcon.SPARKLE, "#D97706")
        )
        tileDefs.forEachIndexed { idx, (lbl, icon, tintHex) ->
            val accentTint = if (c.isDark && tintHex == "#0F172A") c.accent else Color.parseColor(tintHex)
            val softBg = Color.argb(if (c.isDark) 42 else 24, Color.red(accentTint), Color.green(accentTint), Color.blue(accentTint))
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = ThemeEngine.glassCard(c, 20f, d)
                elevation = 2 * d
                setPadding((6 * d).toInt(), (11 * d).toInt(), (6 * d).toInt(), (10 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < 3) marginEnd = (8 * d).toInt()
                }
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    when (idx) {
                        0 -> context.startActivity(Intent(context, MiuseTalkActivity::class.java))
                        1 -> context.startActivity(Intent(context, BroadcastActivity::class.java))
                        2 -> context.startActivity(Intent(context, AutomationActivity::class.java))
                        else -> context.startActivity(Intent(context, PromptVaultActivity::class.java))
                    }
                }
            }
            tile.addView(FrameLayout(context).apply {
                background = ThemeEngine.pillDrawable(softBg, Color.TRANSPARENT, 14f, d)
                layoutParams = LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL }
                addView(MiuseIconView(context, icon, accentTint, strokeDp = 1.9f).apply {
                    layoutParams = FrameLayout.LayoutParams((18 * d).toInt(), (18 * d).toInt()).apply { gravity = Gravity.CENTER }
                })
            })
            tile.addView(TextView(context).apply {
                text = lbl; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary)
                gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (6 * d).toInt() }
            })
            tileRow.addView(tile)
        }
        parent.addView(tileRow)

        // ==================== 4. SEARCH, FILTER (SEMUA / AKTIF / META) & SORT CONTROLS ====================
        val deckHost = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        // Search input + Layout toggle on same row (kept outside deckHost so typing never drops focus!)
        val searchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (9 * d).toInt()
            }
        }
        val searchEt = EditText(context).apply {
            hint = Lang.t(context, "Cari akun, email, atau VM ID...", "Search account, email, or VM ID...")
            setText(host.searchQuery)
            setSelection(text.length)
            setTextColor(c.textPrimary)
            setHintTextColor(c.textSecondary)
            textSize = 13f
            isSingleLine = true
            background = ThemeEngine.glassCard(c, 16f, d)
            setPadding((14 * d).toInt(), (9 * d).toInt(), (14 * d).toInt(), (9 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    host.searchQuery = s?.toString()?.trim().orEmpty()
                    renderAccountDeck(context, deckHost, host)
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        searchRow.addView(searchEt)

        val isGrid = s.layoutMode == "grid"
        searchRow.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = ThemeEngine.glassCard(c, 14f, d)
            setPadding((10 * d).toInt(), (9 * d).toInt(), (10 * d).toInt(), (9 * d).toInt())
            isClickable = true
            setOnClickListener {
                UiKit.haptic(this)
                AppStore.saveSettings(context, AppStore.getSettings(context).copy(layoutMode = if (isGrid) "list" else "grid"))
                host.onLayoutToggled()
            }
            addView(MiuseIconView(context, if (isGrid) MiuseIcon.GRID else MiuseIcon.LIST, c.accent, strokeDp = 1.85f).apply {
                layoutParams = LinearLayout.LayoutParams((16 * d).toInt(), (16 * d).toInt())
            })
        })
        parent.addView(searchRow)

        // Filter & Sort Strip
        val filterScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (10 * d).toInt()
            }
        }
        val filterRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        fun rebuildFilterStrip() {
            filterRow.removeAllViews()
            val curSlots = AppStore.getSlots(context)
            val allCnt = curSlots.size
            val actCnt = curSlots.count { it.isWarm || it.isLoggedIn }
            val metaCnt = curSlots.count { it.accountTag == "meta" || it.savedMetaTs > 0L }

            listOf(
                Triple(0, "Semua ($allCnt)", host.filterMode == 0),
                Triple(1, "Aktif ($actCnt)", host.filterMode == 1),
                Triple(2, "Meta ($metaCnt)", host.filterMode == 2)
            ).forEach { (mode, lbl, active) ->
                filterRow.addView(TextView(context).apply {
                    text = lbl
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (active) c.primaryPillText else c.textPrimary)
                    gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(if (active) c.primaryPill else c.cardBg, c.cardStroke, 14f, d)
                    setPadding((11 * d).toInt(), (6 * d).toInt(), (11 * d).toInt(), (6 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                    setOnClickListener {
                        UiKit.haptic(this)
                        host.filterMode = mode
                        rebuildFilterStrip()
                        renderAccountDeck(context, deckHost, host)
                    }
                })
            }

            val sortLbl = when (host.sortMode) {
                1 -> "↕ Kuota Terbanyak"
                2 -> "↕ Nama A-Z"
                else -> "↕ Baru Dipakai"
            }
            filterRow.addView(TextView(context).apply {
                text = sortLbl
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.accent)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(c.accentSoft, Color.TRANSPARENT, 14f, d)
                setPadding((11 * d).toInt(), (6 * d).toInt(), (11 * d).toInt(), (6 * d).toInt())
                setOnClickListener {
                    UiKit.haptic(this)
                    host.sortMode = (host.sortMode + 1) % 3
                    rebuildFilterStrip()
                    renderAccountDeck(context, deckHost, host)
                }
            })
        }
        rebuildFilterStrip()
        filterScroll.addView(filterRow)
        parent.addView(filterScroll)

        parent.addView(deckHost)
        renderAccountDeck(context, deckHost, host)
    }

    private fun renderAccountDeck(context: Context, deckHost: LinearLayout, host: Host) {
        val d = context.resources.displayMetrics.density
        val c = ThemeEngine.colors(context)
        val s = AppStore.getSettings(context)
        val isEn = Lang.isEn(context)
        val isGrid = s.layoutMode == "grid"
        val mask = s.privacyMaskEnabled
        val q = host.searchQuery.lowercase()

        deckHost.removeAllViews()

        val allSlots = AppStore.getSlots(context)
        val filtered = allSlots.filter { slot ->
            val passFilter = when (host.filterMode) {
                1 -> slot.isWarm || slot.isLoggedIn
                2 -> slot.accountTag == "meta" || slot.savedMetaTs > 0L
                else -> true
            }
            val passSearch = q.isBlank() ||
                slot.name.lowercase().contains(q) ||
                slot.email.lowercase().contains(q) ||
                slot.vmId.lowercase().contains(q)
            passFilter && passSearch
        }.let { list ->
            when (host.sortMode) {
                1 -> list.sortedByDescending { if (it.weeklyTokenPercent >= 0) it.weeklyTokenPercent else -1 }
                2 -> list.sortedBy { it.name.lowercase() }
                else -> list.sortedWith(compareByDescending<SlotAccount> { it.isWarm }.thenByDescending { it.lastActiveTs }.thenBy { it.slotId })
            }
        }

        if (filtered.isEmpty()) {
            val emptyCard = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = ThemeEngine.glassCard(c, 22f, d)
                setPadding((22 * d).toInt(), (26 * d).toInt(), (22 * d).toInt(), (26 * d).toInt())
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    host.openAccountOnboarding()
                }
            }
            emptyCard.addView(TextView(context).apply {
                text = if (allSlots.isEmpty()) Lang.t(context, "Belum ada akun — ketuk untuk tambah", "No accounts yet — tap to add")
                else Lang.t(context, "Tidak ada akun yang cocok dengan filter.", "No accounts match your filter.")
                textSize = 13.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textSecondary)
                gravity = Gravity.CENTER
            })
            deckHost.addView(emptyCard)
            return
        }

        if (isGrid) {
            val grid = GridLayout(context).apply {
                columnCount = 2
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            filtered.forEach { slot ->
                grid.addView(buildGridBentoCard(context, slot, c, isEn, mask, host))
            }
            deckHost.addView(grid)
        } else {
            filtered.forEach { slot ->
                deckHost.addView(buildListEditorialCard(context, slot, c, isEn, mask, host))
            }
        }
    }

    private fun handleCardTap(context: Context, slotId: Int, host: Host) {
        val now = System.currentTimeMillis()
        if (lastTapSlotId == slotId && (now - lastTapTimeMs) < 300L) {
            // DOUBLE-TAP -> Check Quota In-Place!
            pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
            pendingSingleTap = null
            lastTapSlotId = -1
            lastTapTimeMs = 0L
            host.onDoubleTapCheckQuota(slotId)
        } else {
            lastTapSlotId = slotId
            lastTapTimeMs = now
            pendingSingleTap?.let { tapHandler.removeCallbacks(it) }
            val r = Runnable {
                lastTapSlotId = -1
                SlotLauncher.openSlot(context, slotId)
            }
            pendingSingleTap = r
            tapHandler.postDelayed(r, 270L)
        }
    }

    private fun resolveCardColor(slot: SlotAccount, fallback: Int): Int {
        if (slot.cardColorHex.isBlank()) return fallback
        return try { Color.parseColor(slot.cardColorHex) } catch (_: Throwable) { fallback }
    }

    private fun buildGridBentoCard(context: Context, slot: SlotAccount, c: ThemeColors, isEn: Boolean, mask: Boolean, host: Host): LinearLayout {
        val d = context.resources.displayMetrics.density
        val accentCol = resolveCardColor(slot, c.accent)
        val isChecking = slot.slotId in host.checkingQuotaIds

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            elevation = 2 * d
            setPadding((13 * d).toInt(), (13 * d).toInt(), (13 * d).toInt(), (12 * d).toInt())
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins((5 * d).toInt(), (5 * d).toInt(), (5 * d).toInt(), (5 * d).toInt())
            }
            isClickable = true
            UiKit.addPressAnimation(this)
            setOnClickListener {
                UiKit.haptic(this)
                handleCardTap(context, slot.slotId, host)
            }
            setOnLongClickListener {
                UiKit.haptic(this)
                host.openSlotOptionsDialog(slot.slotId, slot.name)
                true
            }
        }

        // Top color accent strip
        card.addView(View(context).apply {
            background = ThemeEngine.pillDrawable(accentCol, Color.TRANSPARENT, 3f, d)
            layoutParams = LinearLayout.LayoutParams((32 * d).toInt(), (3.5f * d).toInt()).apply { bottomMargin = (9 * d).toInt() }
        })

        // Avatar + Circular Token Ring
        val top = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val avatarBox = FrameLayout(context).apply { layoutParams = LinearLayout.LayoutParams((38 * d).toInt(), (38 * d).toInt()) }
        avatarBox.addView(TextView(context).apply {
            text = slot.name.take(1).uppercase()
            textSize = 15.5f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(accentCol, Color.TRANSPARENT, 13f, d)
            layoutParams = FrameLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()).apply { gravity = Gravity.CENTER }
        })
        if (slot.isWarm) {
            avatarBox.addView(View(context).apply {
                background = ThemeEngine.pillDrawable(Color.parseColor("#10B981"), Color.WHITE, 5f, d)
                layoutParams = FrameLayout.LayoutParams((10 * d).toInt(), (10 * d).toInt()).apply { gravity = Gravity.END or Gravity.BOTTOM }
            })
        }
        top.addView(avatarBox)
        top.addView(View(context).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        if (isChecking) {
            top.addView(ProgressBar(context).apply { layoutParams = LinearLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()) })
        } else {
            top.addView(CircularTokenRingView(
                context = context,
                percent = slot.weeklyTokenPercent,
                ringColor = UiKit.tokenBarColor(slot.weeklyTokenPercent, c),
                trackColor = c.accentSoft,
                textColor = c.textPrimary,
                strokeDp = 3.6f,
                labelTextSizeSp = 10f
            ).apply { layoutParams = LinearLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt()) })
        }
        card.addView(top)

        // Masked or raw Name
        card.addView(TextView(context).apply {
            text = AppStore.maskDisplayName(slot.name, mask)
            textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(0, (8 * d).toInt(), 0, (1 * d).toInt())
        })

        // Email or Status/Tag
        val subTxt = when {
            isChecking -> "Mengecek kuota..."
            slot.email.isNotBlank() -> AppStore.maskEmail(slot.email, mask)
            else -> (if (slot.isWarm) "Hangat" else "Siap") + if (slot.planName != "—") " · ${slot.planName}" else ""
        }
        card.addView(TextView(context).apply {
            text = subTxt
            textSize = 10.5f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setTypeface(null, if (isChecking || slot.isWarm) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(when { isChecking -> c.accent; slot.isWarm -> Color.parseColor("#0D9488"); else -> c.textSecondary })
        })

        // Used % • Weekly + Extra tokens
        val usedPct = when {
            slot.weeklyTokenUsedPercent >= 0 -> slot.weeklyTokenUsedPercent
            slot.weeklyTokenPercent >= 0 -> 100 - slot.weeklyTokenPercent
            else -> -1
        }
        val quotaLine = buildString {
            if (usedPct >= 0) append("Used $usedPct% · Weekly")
            else append(if (slot.accountTag == "meta") "Meta · Siap" else "Ketuk 2x cek kuota")
            if (slot.extraTokensLeft != "—" && slot.extraTokensLeft.isNotBlank()) append(" · +${slot.extraTokensLeft}")
        }
        card.addView(TextView(context).apply {
            text = quotaLine
            textSize = 10f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setTextColor(c.textSecondary)
            setPadding(0, (5 * d).toInt(), 0, 0)
        })

        // Optional 1-tap VM ID copy chip
        if (slot.vmId.isNotBlank()) {
            card.addView(TextView(context).apply {
                text = "VM: ${slot.vmId.take(12)} ⧉"
                textSize = 9.5f; setTypeface(null, Typeface.BOLD); setTextColor(accentCol)
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                background = ThemeEngine.pillDrawable(Color.argb(22, Color.red(accentCol), Color.green(accentCol), Color.blue(accentCol)), Color.TRANSPARENT, 8f, d)
                setPadding((7 * d).toInt(), (3 * d).toInt(), (7 * d).toInt(), (3 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (5 * d).toInt() }
                setOnClickListener {
                    UiKit.haptic(this)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("vm_id", slot.vmId))
                    Toast.makeText(context, "VM ID disalin: ${slot.vmId}", Toast.LENGTH_SHORT).show()
                }
            })
        } else {
            val lastUsed = AppStore.formatRelativeTime(slot.lastActiveTs, isEn)
            val resetPart = if (slot.weeklyResetText != "—" && slot.weeklyResetText.isNotBlank()) "Reset ${slot.weeklyResetText} · " else ""
            card.addView(TextView(context).apply {
                text = "$resetPart$lastUsed"
                textSize = 10f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setTextColor(c.textSecondary)
                setPadding(0, (3 * d).toInt(), 0, 0)
            })
        }
        return card
    }

    private fun buildListEditorialCard(context: Context, slot: SlotAccount, c: ThemeColors, isEn: Boolean, mask: Boolean, host: Host): LinearLayout {
        val d = context.resources.displayMetrics.density
        val accentCol = resolveCardColor(slot, c.accent)
        val isChecking = slot.slotId in host.checkingQuotaIds

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            elevation = 2 * d
            setPadding((14 * d).toInt(), (13 * d).toInt(), (14 * d).toInt(), (13 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (9 * d).toInt()
            }
            isClickable = true
            UiKit.addPressAnimation(this)
            setOnClickListener {
                UiKit.haptic(this)
                handleCardTap(context, slot.slotId, host)
            }
            setOnLongClickListener {
                UiKit.haptic(this)
                host.openSlotOptionsDialog(slot.slotId, slot.name)
                true
            }
        }

        val avatarBox = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()).apply { marginEnd = (12 * d).toInt() }
        }
        avatarBox.addView(TextView(context).apply {
            text = slot.name.take(1).uppercase()
            textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(accentCol, Color.TRANSPARENT, 15f, d)
            layoutParams = FrameLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt()).apply { gravity = Gravity.CENTER }
        })
        if (slot.isWarm) {
            avatarBox.addView(View(context).apply {
                background = ThemeEngine.pillDrawable(Color.parseColor("#10B981"), Color.WHITE, 5f, d)
                layoutParams = FrameLayout.LayoutParams((11 * d).toInt(), (11 * d).toInt()).apply { gravity = Gravity.END or Gravity.BOTTOM }
            })
        }
        card.addView(avatarBox)

        val mid = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() } }
        val nameRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        nameRow.addView(TextView(context).apply {
            text = AppStore.maskDisplayName(slot.name, mask)
            textSize = 15.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary)
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        })
        if (slot.accountTag == "meta" || slot.savedMetaTs > 0L) {
            nameRow.addView(TextView(context).apply {
                text = "META"; textSize = 9f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#0D9488"))
                background = ThemeEngine.pillDrawable(c.badgeGreenBg, Color.TRANSPARENT, 7f, d)
                setPadding((6 * d).toInt(), (2 * d).toInt(), (6 * d).toInt(), (2 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
            })
        }
        mid.addView(nameRow)

        val line2 = when {
            isChecking -> "Mengecek kuota..."
            slot.email.isNotBlank() -> AppStore.maskEmail(slot.email, mask)
            else -> AppStore.formatRelativeTime(slot.lastActiveTs, isEn)
        }
        mid.addView(TextView(context).apply {
            text = line2
            textSize = 11f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setTextColor(if (isChecking) c.accent else c.textSecondary)
            setPadding(0, (2 * d).toInt(), 0, 0)
        })

        val usedPct = if (slot.weeklyTokenUsedPercent >= 0) slot.weeklyTokenUsedPercent else if (slot.weeklyTokenPercent >= 0) 100 - slot.weeklyTokenPercent else -1
        val metaLine = buildString {
            if (usedPct >= 0) append("Used $usedPct% · Weekly")
            else append(if (slot.isWarm) "● Hangat" else "○ Siap")
            if (slot.extraTokensLeft != "—" && slot.extraTokensLeft.isNotBlank()) append(" · Extra ${slot.extraTokensLeft}")
            if (slot.vmId.isNotBlank()) append(" · VM ${slot.vmId.take(8)}")
        }
        mid.addView(TextView(context).apply {
            text = metaLine
            textSize = 10.5f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setTextColor(if (slot.isWarm) Color.parseColor("#0D9488") else c.textSecondary)
            setPadding(0, (2 * d).toInt(), 0, 0)
        })
        card.addView(mid)

        card.addView(FrameLayout(context).apply {
            background = ThemeEngine.pillDrawable(c.accentSoft, Color.TRANSPARENT, 12f, d)
            layoutParams = LinearLayout.LayoutParams((34 * d).toInt(), (34 * d).toInt()).apply { marginEnd = (8 * d).toInt() }
            isClickable = true
            setOnClickListener {
                UiKit.haptic(this)
                SlotLauncher.openSlot(context, slot.slotId, openBrowserUrl = slot.lastBrowserUrl.ifBlank { "https://pr.social" })
            }
            addView(MiuseIconView(context, MiuseIcon.GLOBE, c.accent, strokeDp = 1.8f).apply {
                layoutParams = FrameLayout.LayoutParams((17 * d).toInt(), (17 * d).toInt()).apply { gravity = Gravity.CENTER }
            })
        })

        if (isChecking) {
            card.addView(ProgressBar(context).apply { layoutParams = LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()) })
        } else {
            card.addView(CircularTokenRingView(
                context = context,
                percent = slot.weeklyTokenPercent,
                ringColor = UiKit.tokenBarColor(slot.weeklyTokenPercent, c),
                trackColor = c.accentSoft,
                textColor = c.textPrimary,
                strokeDp = 3.8f,
                labelTextSizeSp = 10.5f
            ).apply { layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt()) })
        }
        return card
    }
}
