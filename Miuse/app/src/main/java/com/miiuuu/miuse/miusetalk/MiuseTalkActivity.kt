package com.miiuuu.miuse.miusetalk

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.*
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MiuseTalkActivity : AppCompatActivity() {

    private var activeTab = 0 // 0=Chat, 1=Anggota, 2=Stok, 3=Skill, 4=Stat
    private var activeRoomId = "general"

    private lateinit var tabBar: LinearLayout
    private lateinit var contentHost: FrameLayout

    private var msgScrollRef: ScrollView? = null
    private var msgListRef: LinearLayout? = null
    private var statusBannerBoxRef: LinearLayout? = null
    private var statusBannerRef: TextView? = null
    private var stopRelayBtnRef: TextView? = null
    private var relayChipRef: TextView? = null
    private var inputBoxRef: EditText? = null
    private var lastRenderedSignature: String = ""

    private val handler = Handler(Looper.getMainLooper())
    private var pollTick = 0
    private val pollRunnable = object : Runnable {
        override fun run() {
            pollTick++
            if (pollTick % 6 == 0) {
                AppStore.syncLiveWarmStates(this@MiuseTalkActivity)
            }
            if (activeTab == 0) refreshMessagesIfChanged()
            handler.postDelayed(this, 500L)
        }
    }

    private val talkReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                SlotLauncher.ACTION_MIUSETALK_UPDATED -> {
                    if (!AppStore.isRelayActive(this@MiuseTalkActivity, activeRoomId)) {
                        statusBannerBoxRef?.visibility = View.GONE
                    }
                    if (activeTab == 0) refreshMessagesIfChanged(force = true)
                }
                SlotLauncher.ACTION_MIUSETALK_STATUS -> {
                    val txt = intent.getStringExtra(SlotLauncher.EXTRA_TALK_STATUS_TEXT).orEmpty()
                    if (txt.isNotBlank()) {
                        statusBannerRef?.text = "⏳ $txt"
                        stopRelayBtnRef?.visibility = View.VISIBLE
                        statusBannerBoxRef?.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeTab = intent.getIntExtra("open_subtab", 0).coerceIn(0, 4)
        val filter = IntentFilter().apply {
            addAction(SlotLauncher.ACTION_MIUSETALK_UPDATED)
            addAction(SlotLauncher.ACTION_MIUSETALK_STATUS)
        }
        ContextCompat.registerReceiver(this, talkReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        buildShell()
        AppStore.syncLiveWarmStates(this)
        handler.postDelayed(pollRunnable, 500L)
    }

    override fun onResume() {
        super.onResume()
        AppStore.syncLiveWarmStates(this)
        if (activeTab == 0) {
            renderTabs()
            refreshMessagesIfChanged(force = true)
        } else if (activeTab == 1) {
            renderTabs()
            renderMembersTab()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(pollRunnable)
        try { unregisterReceiver(talkReceiver) } catch (_: Throwable) {}
        super.onDestroy()
    }

    private fun buildShell() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((14 * d).toInt(), (42 * d).toInt(), (14 * d).toInt(), (16 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(col) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding((14 * d).toInt(), sys.top + (12 * d).toInt(), (14 * d).toInt(), sys.bottom + (12 * d).toInt())
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, (12 * d).toInt())
        }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK, 40) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (12 * d).toInt()
        })
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply { text = "MIUSE TALK TIM"; textSize = 18f; letterSpacing = 0.12f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        titleCol.addView(TextView(this).apply { text = "KERJA SAMA TIM & SALING BALAS TANPA BATAS"; textSize = 10f; setTextColor(Color.parseColor("#0D9488")); setTypeface(null, Typeface.BOLD) })
        header.addView(titleCol)
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.REFRESH, 38) {
            val warm = AppStore.getSlots(this@MiuseTalkActivity).filter { it.isWarm }
            if (warm.isEmpty()) {
                Toast.makeText(this@MiuseTalkActivity, "Belum ada akun hangat untuk diambil balasannya.", Toast.LENGTH_SHORT).show()
            } else {
                warm.forEach { SlotLauncher.pullLastReplyFromWarmSlot(this@MiuseTalkActivity, it.slotId, activeRoomId) }
                Toast.makeText(this@MiuseTalkActivity, "Mengambil balasan terbaru...", Toast.LENGTH_SHORT).show()
            }
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (8 * d).toInt()
        })
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.EXPORT, 38) {
            exportRoomTranscript()
        }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (8 * d).toInt()
        })
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.TRASH, 38) {
            AlertDialog.Builder(this@MiuseTalkActivity)
                .setTitle("Bersihkan chat ruangan ini?")
                .setPositiveButton("Bersihkan") { _, _ ->
                    AppStore.stopRelaySession(this@MiuseTalkActivity)
                    statusBannerBoxRef?.visibility = View.GONE
                    AppStore.clearRoomMessages(this@MiuseTalkActivity, activeRoomId)
                    refreshMessagesIfChanged(force = true)
                }
                .setNegativeButton("Batal", null)
                .show()
        })
        col.addView(header)

        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 20f, d)
            setPadding((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (10 * d).toInt()
            }
        }
        col.addView(tabBar)

        contentHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        col.addView(contentHost)

        root.addView(col)
        setContentView(root)
        renderTabs()
        renderActiveTab()
    }

    private fun renderTabs() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val memberCount = AppStore.getRoomMembers(this, activeRoomId).count { it.enabled }
        val anggotaLabel = if (memberCount > 0) "Anggota ($memberCount)" else "Anggota"

        tabBar.removeAllViews()
        listOf("Chat", anggotaLabel, "Stok", "Skill", "Stat").forEachIndexed { idx, label ->
            val selected = idx == activeTab
            tabBar.addView(TextView(this).apply {
                text = label
                textSize = 11.5f
                maxLines = 1
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (selected) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = if (selected) ThemeEngine.pillDrawable(c.primaryPill, Color.TRANSPARENT, 16f, d) else null
                setPadding((2 * d).toInt(), (9 * d).toInt(), (2 * d).toInt(), (9 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, if (idx == 1) 1.35f else 1f)
                setOnClickListener {
                    activeTab = idx
                    renderTabs()
                    renderActiveTab()
                }
            })
        }
    }

    private fun renderActiveTab() {
        contentHost.removeAllViews()
        msgScrollRef = null
        msgListRef = null
        statusBannerBoxRef = null
        statusBannerRef = null
        stopRelayBtnRef = null
        relayChipRef = null
        inputBoxRef = null
        lastRenderedSignature = ""
        when (activeTab) {
            0 -> renderChatTab()
            1 -> renderMembersTab()
            2 -> renderStockTab()
            3 -> renderSkillsTab()
            else -> renderStatsTab()
        }
    }

    private fun buildRoomSelectorStrip(onRoomChanged: () -> Unit): HorizontalScrollView {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val roomScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (8 * d).toInt()
            }
        }
        val roomRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        AppStore.getMiuseTalkRooms(this).forEach { room ->
            val active = room.id == activeRoomId
            roomRow.addView(TextView(this).apply {
                text = "# ${room.name}"
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (active) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (active) c.primaryPill else c.cardBg, c.cardStroke, 16f, d)
                setPadding((12 * d).toInt(), (7 * d).toInt(), (12 * d).toInt(), (7 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    activeRoomId = room.id
                    renderTabs()
                    onRoomChanged()
                }
            })
        }
        roomRow.addView(TextView(this).apply {
            text = "+ Divisi"
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.accent)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.cardBg, c.accent, 16f, d)
            setPadding((12 * d).toInt(), (7 * d).toInt(), (12 * d).toInt(), (7 * d).toInt())
            setOnClickListener { showAddRoomDialog(onRoomChanged) }
        })
        roomScroll.addView(roomRow)
        return roomScroll
    }

    // ==================== TAB 0: CHAT TIM ====================
    private fun renderChatTab() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        col.addView(buildRoomSelectorStrip { renderChatTab() })

        // Relay Mode Pill + Room Members Strip + Quick "+ Anggota" Button
        val allSlots = AppStore.syncLiveWarmStates(this)
        val slotsById = allSlots.associateBy { it.slotId }
        val roomMembers = AppStore.getRoomMembers(this, activeRoomId).filter { it.enabled && slotsById.containsKey(it.slotId) }

        val memberScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (8 * d).toInt() }
        }
        val memberRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        val relayChip = TextView(this).apply {
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding((11 * d).toInt(), (5 * d).toInt(), (11 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            fun updateStyle() {
                val st = AppStore.getSettings(this@MiuseTalkActivity)
                if (st.teamRelayEnabled) {
                    val lim = if (st.teamRelayMaxRounds <= 0) "∞" else "${st.teamRelayMaxRounds}x"
                    text = "⇄ Saling Balas: $lim"
                    setTextColor(Color.WHITE)
                    background = ThemeEngine.pillDrawable(c.accent, Color.TRANSPARENT, 14f, d)
                } else {
                    text = "⇄ Saling Balas: Mati"
                    setTextColor(c.textSecondary)
                    background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
                }
            }
            updateStyle()
            setOnClickListener {
                val st = AppStore.getSettings(this@MiuseTalkActivity)
                val (nextEnabled, nextMax) = when {
                    !st.teamRelayEnabled -> true to 0 // Unlimited ∞
                    st.teamRelayMaxRounds <= 0 -> true to 5
                    st.teamRelayMaxRounds == 5 -> true to 10
                    st.teamRelayMaxRounds == 10 -> true to 25
                    else -> false to 0
                }
                AppStore.saveSettings(this@MiuseTalkActivity, st.copy(teamRelayEnabled = nextEnabled, teamRelayMaxRounds = nextMax))
                if (!nextEnabled) AppStore.stopRelaySession(this@MiuseTalkActivity)
                updateStyle()
                val label = when {
                    !nextEnabled -> "Saling Balas: MATI"
                    nextMax <= 0 -> "Saling Balas: ∞ TANPA BATAS (stop manual)"
                    else -> "Saling Balas: $nextMax putaran"
                }
                Toast.makeText(this@MiuseTalkActivity, label, Toast.LENGTH_SHORT).show()
            }
        }
        relayChipRef = relayChip
        memberRow.addView(relayChip)

        // Quick Panaskan Semua Anggota button (auto-wakes closed sessions & returns here!)
        memberRow.addView(TextView(this).apply {
            text = "Panaskan Semua"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0D9488"))
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.badgeGreenBg, Color.parseColor("#440D9488"), 14f, d)
            setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            setOnClickListener { warmUpClosedTeamMembers() }
        })

        // Quick + Anggota button
        memberRow.addView(TextView(this).apply {
            text = "+ Anggota"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.accent)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.cardBg, c.accent, 14f, d)
            setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            setOnClickListener {
                activeTab = 1
                renderTabs()
                renderActiveTab()
            }
        })

        val displayList: List<Pair<SlotAccount, String?>> = if (roomMembers.isNotEmpty()) {
            roomMembers.mapNotNull { m -> slotsById[m.slotId]?.let { it to m.role } }
        } else {
            allSlots.map { it to null }
        }

        if (displayList.isEmpty()) {
            memberRow.addView(TextView(this).apply { text = "Belum ada akun"; textSize = 11.5f; setTextColor(c.textSecondary) })
        } else {
            displayList.forEach { (slot, role) ->
                val warm = slot.isWarm
                val rolePart = if (!role.isNullOrBlank()) " · $role" else ""
                memberRow.addView(TextView(this).apply {
                    text = (if (warm) "● " else "○ ") + slot.name + rolePart
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (warm) Color.parseColor("#0D9488") else c.textSecondary)
                    gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(if (warm) c.badgeGreenBg else c.cardBg, c.cardStroke, 14f, d)
                    setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                    setOnClickListener {
                        if (!warm) {
                            Toast.makeText(this@MiuseTalkActivity, "Membuka ${slot.name} agar aktif...", Toast.LENGTH_SHORT).show()
                            SlotLauncher.openSlot(this@MiuseTalkActivity, slot.slotId)
                        } else {
                            inputBoxRef?.append("@${slot.name.replace(" ", "")} ")
                            inputBoxRef?.requestFocus()
                        }
                    }
                })
            }
        }
        memberScroll.addView(memberRow)
        col.addView(memberScroll)

        val msgScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val msgList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        msgScroll.addView(msgList)
        col.addView(msgScroll)

        msgScrollRef = msgScroll
        msgListRef = msgList

        val statusBannerBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
            setPadding((12 * d).toInt(), (7 * d).toInt(), (8 * d).toInt(), (7 * d).toInt())
            visibility = if (AppStore.isRelayActive(this@MiuseTalkActivity, activeRoomId)) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (6 * d).toInt() }
        }
        val statusBanner = TextView(this).apply {
            text = if (AppStore.isRelayActive(this@MiuseTalkActivity, activeRoomId)) "⇄ Diskusi saling balas sedang berlangsung..." else ""
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.accent)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val stopRelayBtn = TextView(this).apply {
            text = "Stop"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT, 12f, d)
            setPadding((12 * d).toInt(), (5 * d).toInt(), (12 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (8 * d).toInt() }
            setOnClickListener {
                AppStore.stopRelaySession(this@MiuseTalkActivity)
                statusBannerBox.visibility = View.GONE
                Toast.makeText(this@MiuseTalkActivity, "Diskusi saling balas dihentikan.", Toast.LENGTH_SHORT).show()
            }
        }
        statusBannerBox.addView(statusBanner)
        statusBannerBox.addView(stopRelayBtn)
        statusBannerBoxRef = statusBannerBox
        statusBannerRef = statusBanner
        stopRelayBtnRef = stopRelayBtn
        col.addView(statusBannerBox)

        val inputBox = EditText(this).apply {
            hint = "Ketik topik diskusi tim (atau @nama)..."
            setHintTextColor(c.textSecondary)
            setTextColor(c.textPrimary)
            textSize = 14f
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 20f, d)
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() }
        }
        inputBoxRef = inputBox

        val toolRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, (8 * d).toInt(), 0, (6 * d).toInt()) }
        fun addToolChip(label: String, onClick: () -> Unit) {
            toolRow.addView(TextView(this).apply {
                text = label
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
                setPadding((10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener { onClick() }
            })
        }
        addToolChip("Prompt") {
            val prompts = AppStore.getPromptTemplates(this)
            if (prompts.isEmpty()) {
                Toast.makeText(this, "Pustaka Prompt kosong.", Toast.LENGTH_SHORT).show()
            } else {
                AlertDialog.Builder(this)
                    .setTitle("Sisipkan dari Pustaka Prompt")
                    .setItems(prompts.map { "${it.title} (${it.category})" }.toTypedArray()) { _, which ->
                        inputBox.setText(prompts[which].body)
                        inputBox.setSelection(inputBox.text.length)
                        inputBox.requestFocus()
                    }
                    .show()
            }
        }
        addToolChip("@Mention") {
            val curSlots = AppStore.getSlots(this)
            val names = if (curSlots.isEmpty()) arrayOf("@Semua") else (listOf("@Semua") + curSlots.map { "@${it.name.replace(" ", "")}" }).toTypedArray()
            AlertDialog.Builder(this).setTitle("Mention Anggota").setItems(names) { _, which ->
                inputBox.append("${names[which]} ")
                inputBox.requestFocus()
            }.show()
        }
        addToolChip("+ Polling") { showCreatePollDialog() }
        addToolChip("+ Izin") { showCreateApprovalDialog() }
        addToolChip("+ Skill") { showCreateSkillDialog() }
        col.addView(toolRow)

        val sendRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        sendRow.addView(inputBox)
        sendRow.addView(
            UiKit.pillButton(this, "Kirim", MiuseIcon.SEND, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, radiusDp = 20f, heightDp = 42, textSizeSp = 13.5f) {
                val txt = inputBox.text.toString().trim()
                if (txt.isEmpty()) return@pillButton
                inputBox.setText("")
                dispatchTeamMessage(txt)
            }
        )
        col.addView(sendRow)

        contentHost.removeAllViews()
        contentHost.addView(col)
        refreshMessagesIfChanged(force = true)
    }

    // ==================== TAB 1: PANEL ANGGOTA TIM (Dedicated Member Manager) ====================
    private fun renderMembersTab() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val st = AppStore.getSettings(this)
        val allSlots = AppStore.syncLiveWarmStates(this)
        val slotsById = allSlots.associateBy { it.slotId }
        val members = AppStore.getRoomMembers(this, activeRoomId).filter { slotsById.containsKey(it.slotId) }
        val roomName = AppStore.getMiuseTalkRooms(this).firstOrNull { it.id == activeRoomId }?.name ?: "Tim"

        val outerCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }

        outerCol.addView(buildRoomSelectorStrip { renderMembersTab() })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Card 1: Pengaturan Saling Balas (Unlimited ∞ Default) & Jeda
        val configCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 20f, d)
            setPadding((15 * d).toInt(), (14 * d).toInt(), (15 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }
        val cfgHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        cfgHdr.addView(TextView(this).apply {
            text = "Mode Diskusi & Saling Balas"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val statusBadge = when {
            !st.teamRelayEnabled -> "MATI"
            st.teamRelayMaxRounds <= 0 -> "∞ TANPA BATAS"
            else -> "${st.teamRelayMaxRounds} PUTARAN"
        }
        cfgHdr.addView(TextView(this).apply {
            text = statusBadge
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (st.teamRelayEnabled) c.badgeGreenText else c.textSecondary)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(if (st.teamRelayEnabled) c.badgeGreenBg else c.cardBg, c.cardStroke, 10f, d)
            setPadding((9 * d).toInt(), (4 * d).toInt(), (9 * d).toInt(), (4 * d).toInt())
        })
        configCard.addView(cfgHdr)

        configCard.addView(TextView(this).apply {
            text = "Pilih batas putaran estafet antar anggota (pilih ∞ agar terus saling membalas sampai kamu tekan Stop)."
            textSize = 12f
            setTextColor(c.textSecondary)
            setPadding(0, (4 * d).toInt(), 0, (10 * d).toInt())
        })

        // Mode Pills: ∞ Tanpa Batas | 5x | 10x | Mati
        val modeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            Triple("∞ Tanpa Batas", true, 0),
            Triple("5x", true, 5),
            Triple("10x", true, 10),
            Triple("Mati", false, 0)
        ).forEachIndexed { idx, (lbl, en, maxR) ->
            val picked = (st.teamRelayEnabled == en) && (!en || st.teamRelayMaxRounds == maxR)
            modeRow.addView(TextView(this).apply {
                text = lbl
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (picked) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (picked) c.primaryPill else c.cardBg, c.cardStroke, 14f, d)
                setPadding((6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt(), (8 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, if (idx == 0) 1.5f else 1f).apply {
                    if (idx < 3) marginEnd = (6 * d).toInt()
                }
                setOnClickListener {
                    AppStore.saveSettings(this@MiuseTalkActivity, AppStore.getSettings(this@MiuseTalkActivity).copy(teamRelayEnabled = en, teamRelayMaxRounds = maxR))
                    if (!en) AppStore.stopRelaySession(this@MiuseTalkActivity)
                    renderMembersTab()
                }
            })
        }
        configCard.addView(modeRow)

        // Jeda antar balasan row
        val delayRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (12 * d).toInt(), 0, (8 * d).toInt())
        }
        delayRow.addView(TextView(this).apply {
            text = "Jeda antar giliran:"
            textSize = 12f
            setTextColor(c.textSecondary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        listOf(1, 2, 4, 6).forEach { sec ->
            val picked = st.teamRelayDelaySec == sec
            delayRow.addView(TextView(this).apply {
                text = "${sec}d"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (picked) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (picked) c.primaryPill else c.cardBg, c.cardStroke, 12f, d)
                setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
                setOnClickListener {
                    AppStore.saveSettings(this@MiuseTalkActivity, AppStore.getSettings(this@MiuseTalkActivity).copy(teamRelayDelaySec = sec))
                    renderMembersTab()
                }
            })
        }
        configCard.addView(delayRow)

        // Shared 5-message Context Switch
        val ctxRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (4 * d).toInt(), 0, 0)
        }
        ctxRow.addView(TextView(this).apply {
            text = "Kirim 5 pesan terakhir agar diskusi nyambung"
            textSize = 12.5f
            setTextColor(c.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (10 * d).toInt() }
        })
        ctxRow.addView(MiuseSwitch(this, st.teamRelayShareContext, c.accent, Color.parseColor("#886A6288")) { on ->
            AppStore.saveSettings(this@MiuseTalkActivity, AppStore.getSettings(this@MiuseTalkActivity).copy(teamRelayShareContext = on))
        })
        configCard.addView(ctxRow)
        list.addView(configCard)

        // Card 2: Add Member Buttons
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }
        btnRow.addView(
            UiKit.pillButton(this, "Tambah Anggota", MiuseIcon.PLUS, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 46, textSizeSp = 13.5f) {
                showAddMemberDialog()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f).apply { marginEnd = (8 * d).toInt() } }
        )
        btnRow.addView(
            UiKit.pillButton(this, "+ Semua Akun", null, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 46, textSizeSp = 13f) {
                val added = AppStore.addAllSlotsToRoom(this, activeRoomId)
                Toast.makeText(this, if (added > 0) "$added anggota ditambahkan ke #$roomName!" else "Semua akun sudah ada di #$roomName.", Toast.LENGTH_SHORT).show()
                renderTabs()
                renderMembersTab()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        )
        list.addView(btnRow)

        // Member Roster Header
        val warmInRoom = members.count { it.enabled && (slotsById[it.slotId]?.isWarm == true) }
        list.addView(TextView(this).apply {
            text = "ANGGOTA #$roomName (${members.size} terdaftar · $warmInRoom hangat)"
            textSize = 11f
            letterSpacing = 0.1f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textSecondary)
            setPadding((4 * d).toInt(), (2 * d).toInt(), 0, (8 * d).toInt())
        })

        if (members.isEmpty()) {
            list.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((18 * d).toInt(), (22 * d).toInt(), (18 * d).toInt(), (22 * d).toInt())
                addView(TextView(this@MiuseTalkActivity).apply {
                    text = "Belum ada anggota ditambahkan ke #$roomName.\n\nKetuk \"Tambah Anggota\" di atas untuk memasukkan akun beserta perannya (misal Riset, Eksekutor, Reviewer) agar mereka bisa langsung bekerja sama & saling membalas tanpa batas."
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(c.textSecondary)
                })
            })
        } else {
            members.forEachIndexed { idx, member ->
                val slot = slotsById[member.slotId] ?: return@forEachIndexed
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = ThemeEngine.glassCard(c, 20f, d)
                    setPadding((14 * d).toInt(), (13 * d).toInt(), (14 * d).toInt(), (13 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
                }

                val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                top.addView(TextView(this).apply {
                    text = "${idx + 1}"
                    textSize = 13f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(if (member.enabled) c.accent else c.cardStroke, Color.TRANSPARENT, 17f, d)
                    layoutParams = LinearLayout.LayoutParams((34 * d).toInt(), (34 * d).toInt()).apply { marginEnd = (10 * d).toInt() }
                })

                val info = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() }
                }
                val nameRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                nameRow.addView(TextView(this).apply {
                    text = slot.name
                    textSize = 15f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(c.textPrimary)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (8 * d).toInt() }
                })
                nameRow.addView(TextView(this).apply {
                    text = member.role
                    textSize = 10.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(c.accent)
                    background = ThemeEngine.pillDrawable(Color.parseColor("#226C4CE6"), Color.TRANSPARENT, 10f, d)
                    setPadding((8 * d).toInt(), (2 * d).toInt(), (8 * d).toInt(), (2 * d).toInt())
                })
                info.addView(nameRow)
                info.addView(TextView(this).apply {
                    text = (if (slot.isWarm) "● Hangat (siap diskusi)" else "○ Belum dibuka") +
                        if (slot.weeklyTokenPercent >= 0) " · Sisa ${slot.weeklyTokenPercent}%" else ""
                    textSize = 11.5f
                    setTextColor(if (slot.isWarm) Color.parseColor("#0D9488") else c.textSecondary)
                    setPadding(0, (2 * d).toInt(), 0, 0)
                })
                top.addView(info)

                top.addView(MiuseSwitch(this, member.enabled, c.accent, Color.parseColor("#886A6288")) { on ->
                    AppStore.toggleRoomMember(this@MiuseTalkActivity, activeRoomId, member.slotId, on)
                    renderTabs()
                })
                card.addView(top)

                if (member.instruction.isNotBlank()) {
                    card.addView(TextView(this).apply {
                        text = "Fokus: ${member.instruction}"
                        textSize = 12f
                        setTextColor(c.textSecondary)
                        setPadding(0, (8 * d).toInt(), 0, (4 * d).toInt())
                    })
                }

                val actions = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, (8 * d).toInt(), 0, 0)
                }
                fun smallBtn(lbl: String, fill: Int, fg: Int, onClick: () -> Unit) = TextView(this).apply {
                    text = lbl
                    textSize = 11.5f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(fg)
                    gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(fill, c.cardStroke, 12f, d)
                    setPadding((11 * d).toInt(), (5 * d).toInt(), (11 * d).toInt(), (5 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                    setOnClickListener { onClick() }
                }
                actions.addView(smallBtn("Ubah Peran", c.cardBg, c.textPrimary) { showEditMemberDialog(member, slot.name) })
                if (!slot.isWarm) {
                    actions.addView(smallBtn("Buka Akun", c.badgeGreenBg, c.badgeGreenText) {
                        SlotLauncher.openSlot(this@MiuseTalkActivity, slot.slotId)
                    })
                }
                actions.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                actions.addView(smallBtn("Hapus", Color.parseColor("#18DC2626"), Color.parseColor("#DC2626")) {
                    AppStore.removeRoomMember(this@MiuseTalkActivity, activeRoomId, member.slotId)
                    renderTabs()
                    renderMembersTab()
                })
                card.addView(actions)
                list.addView(card)
            }
        }

        scroll.addView(list)
        outerCol.addView(scroll)
        contentHost.removeAllViews()
        contentHost.addView(outerCol)
    }

    private fun showAddMemberDialog() {
        val allSlots = AppStore.getSlots(this)
        if (allSlots.isEmpty()) {
            Toast.makeText(this, "Belum ada akun. Tambahkan akun dulu di tab Akun.", Toast.LENGTH_LONG).show()
            return
        }
        val existingIds = AppStore.getRoomMembers(this, activeRoomId).map { it.slotId }.toSet()
        val available = allSlots.filter { it.slotId !in existingIds }
        if (available.isEmpty()) {
            Toast.makeText(this, "Semua akun sudah masuk ke ruangan ini.", Toast.LENGTH_SHORT).show()
            return
        }

        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (4 * d).toInt())
        }
        box.addView(TextView(this).apply { text = "Pilih Akun:"; textSize = 12.5f; setTypeface(null, Typeface.BOLD) })
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MiuseTalkActivity, android.R.layout.simple_spinner_dropdown_item, available.map {
                "${it.name} ${if (it.isWarm) "(Hangat)" else "(Belum dibuka)"}"
            })
        }
        box.addView(spinner)

        val roleEt = EditText(this).apply { hint = "Peran / Jabatan (mis. Riset & Strategi)"; setText("Riset & Strategi") }
        val instrEt = EditText(this).apply { hint = "Instruksi khusus (opsional)" }

        val presetScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, (8 * d).toInt(), 0, (4 * d).toInt()) }
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "Riset & Strategi" to "Cari ide & susun kerangka langkah kerja, lalu oper ke rekan.",
            "Eksekutor" to "Langsung buat draft/eksekusi konkret dari rencana tim.",
            "Reviewer / QA" to "Cek kekurangan/celah & beri perbaikan singkat.",
            "Copywriter" to "Tulis naskah & hook yang menarik lalu minta masukan tim.",
            "Koordinator" to "Bagi tugas, rangkum keputusan, dan jaga arah diskusi."
        ).forEach { (roleLbl, instrText) ->
            presetRow.addView(TextView(this).apply {
                text = roleLbl
                textSize = 11.5f
                setTextColor(Color.parseColor("#5B3DD6"))
                background = ThemeEngine.pillDrawable(Color.parseColor("#EFEAFC"), Color.parseColor("#556C4CE6"), 12f, d)
                setPadding((10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    roleEt.setText(roleLbl)
                    instrEt.setText(instrText)
                }
            })
        }
        presetScroll.addView(presetRow)
        box.addView(presetScroll)
        box.addView(roleEt)
        box.addView(instrEt)

        AlertDialog.Builder(this)
            .setTitle("Tambah Anggota Tim")
            .setView(box)
            .setPositiveButton("Tambahkan") { _, _ ->
                val pickedSlot = available.getOrNull(spinner.selectedItemPosition) ?: return@setPositiveButton
                val role = roleEt.text.toString().trim().ifBlank { "Anggota Tim" }
                val instr = instrEt.text.toString().trim()
                AppStore.upsertRoomMember(this, TeamMember(activeRoomId, pickedSlot.slotId, role, instr, true))
                Toast.makeText(this, "${pickedSlot.name} ditambahkan sebagai $role!", Toast.LENGTH_SHORT).show()
                renderTabs()
                renderMembersTab()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showEditMemberDialog(member: TeamMember, slotName: String) {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (4 * d).toInt())
        }
        val roleEt = EditText(this).apply { hint = "Peran / Jabatan"; setText(member.role) }
        val instrEt = EditText(this).apply { hint = "Instruksi khusus"; setText(member.instruction) }
        box.addView(roleEt)
        box.addView(instrEt)
        AlertDialog.Builder(this)
            .setTitle("Ubah Peran $slotName")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                AppStore.upsertRoomMember(
                    this,
                    member.copy(
                        role = roleEt.text.toString().trim().ifBlank { "Anggota Tim" },
                        instruction = instrEt.text.toString().trim()
                    )
                )
                renderMembersTab()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun warmUpClosedTeamMembers() {
        val allSlots = AppStore.syncLiveWarmStates(this)
        val slotsById = allSlots.associateBy { it.slotId }
        val members = AppStore.getRoomMembers(this, activeRoomId).filter { it.enabled }
        val pool = if (members.isNotEmpty()) members.mapNotNull { slotsById[it.slotId] } else allSlots
        val cold = pool.filterNot { it.isWarm }
        if (cold.isEmpty()) {
            Toast.makeText(this, "Semua akun tim sudah hangat & siap!", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(this, "Memanaskan ${cold.size} akun tertutup secara otomatis...", Toast.LENGTH_SHORT).show()
        cold.forEachIndexed { idx, slot ->
            handler.postDelayed({
                SlotLauncher.openSlot(this@MiuseTalkActivity, slot.slotId, wakeOnly = true, autoReturnToTalk = true)
            }, idx * 2400L)
        }
    }

    private fun dispatchTeamMessage(txt: String) {
        AppStore.addMiuseTalkMessage(this, MiuseTalkMessage(UUID.randomUUID().toString(), activeRoomId, "Kamu", txt))
        refreshMessagesIfChanged(force = true)

        val allSlots = AppStore.syncLiveWarmStates(this)
        if (allSlots.isEmpty()) {
            AppStore.addMiuseTalkMessage(this, MiuseTalkMessage(UUID.randomUUID().toString(), activeRoomId, "Sistem Miuse", "Belum ada akun tertaut. Tambahkan akun di tab Akun agar bisa dibalas langsung."))
            refreshMessagesIfChanged(force = true)
            return
        }

        val slotsById = allSlots.associateBy { it.slotId }
        val roomMembers = AppStore.getRoomMembers(this, activeRoomId).filter { it.enabled && slotsById.containsKey(it.slotId) }
        val poolSlots = if (roomMembers.isNotEmpty()) roomMembers.mapNotNull { slotsById[it.slotId] } else allSlots
        val memberBySlotId = roomMembers.associateBy { it.slotId }

        val mentions = Regex("@([A-Za-z0-9_]+)").findAll(txt).map { it.groupValues[1].lowercase() }.toSet()
        val targets = if (mentions.isEmpty() || "semua" in mentions || "all" in mentions) {
            poolSlots
        } else {
            val matched = poolSlots.filter { slot ->
                val cleanName = slot.name.replace(" ", "").lowercase()
                cleanName in mentions || slot.name.lowercase() in mentions
            }
            if (matched.isNotEmpty()) matched else poolSlots
        }

        val cleanPrompt = txt.replace(Regex("@[A-Za-z0-9_]+\\s*"), "").trim().ifBlank { txt }
        val reqId = UUID.randomUUID().toString()
        val warmTargets = targets.filter { it.isWarm }
        val st = AppStore.getSettings(this)
        val useRelay = st.teamRelayEnabled && poolSlots.size >= 2

        if (useRelay && targets.isNotEmpty()) {
            AppStore.startRelaySession(this, activeRoomId, st.teamRelayMaxRounds) // 0 = Unlimited ∞
            val firstSpeaker = warmTargets.firstOrNull() ?: targets.first()
            val firstMember = memberBySlotId[firstSpeaker.slotId]
            val rosterSummary = AppStore.buildTeamRosterSummary(this, activeRoomId)
            val recentCtx = if (st.teamRelayShareContext) AppStore.buildRecentContextBlock(this, activeRoomId, 5) else ""
            val roleGuide = if (firstMember != null) {
                "Peranmu: ${firstMember.role}." + if (firstMember.instruction.isNotBlank()) " Fokus kerjamu: ${firstMember.instruction}" else ""
            } else {
                "Peranmu: Anggota Tim."
            }
            val promptWithContext = buildString {
                append("[Diskusi Tim Miuse · Anggota: $rosterSummary]\n")
                if (recentCtx.isNotBlank()) {
                    append("Riwayat diskusi terakhir:\n$recentCtx\n\n")
                }
                append("Arahan dari Bos: \"$cleanPrompt\"\n")
                append("Kamu adalah ${firstSpeaker.name}. $roleGuide ")
                append("Mulai kerjakan bagianmu secara singkat dan konkret; jawabanmu akan langsung diteruskan ke rekan tim lainnya untuk saling membalas dan bekerja sama.")
            }
            if (firstSpeaker.isWarm) {
                SlotLauncher.sendTalkPromptToWarmSlot(this, firstSpeaker.slotId, activeRoomId, reqId, promptWithContext)
            } else {
                // Auto-wake closed first speaker and bounce right back to Chat Tim!
                SlotLauncher.openSlot(this, firstSpeaker.slotId, talkMessage = promptWithContext, talkRoomId = activeRoomId, talkReqId = reqId, autoReturnToTalk = true)
            }
            val limLabel = if (st.teamRelayMaxRounds <= 0) "∞" else "${st.teamRelayMaxRounds}x"
            val wakeNote = if (firstSpeaker.isWarm) "" else " (auto-buka sesi)"
            statusBannerRef?.text = "⇄ Saling Balas ($limLabel): mulai dari ${firstSpeaker.name}$wakeNote..."
            stopRelayBtnRef?.visibility = View.VISIBLE
            statusBannerBoxRef?.visibility = View.VISIBLE
        } else {
            AppStore.stopRelaySession(this)
            val firstCold = targets.firstOrNull { !it.isWarm }
            warmTargets.forEach { slot ->
                val mem = memberBySlotId[slot.slotId]
                val msgToSend = if (mem != null) {
                    "[Peranmu: ${mem.role}${if (mem.instruction.isNotBlank()) " · ${mem.instruction}" else ""}] $cleanPrompt"
                } else cleanPrompt
                SlotLauncher.sendTalkPromptToWarmSlot(this, slot.slotId, activeRoomId, reqId, msgToSend)
            }
            if (warmTargets.isEmpty() && firstCold != null) {
                SlotLauncher.openSlot(this, firstCold.slotId, talkMessage = cleanPrompt, talkRoomId = activeRoomId, talkReqId = reqId, autoReturnToTalk = true)
                statusBannerRef?.text = "Auto-membuka ${firstCold.name} & mengirim pesan..."
                stopRelayBtnRef?.visibility = View.GONE
                statusBannerBoxRef?.visibility = View.VISIBLE
            } else if (warmTargets.isNotEmpty()) {
                statusBannerRef?.text = "Mengirim ke ${warmTargets.joinToString(", ") { it.name }} — menunggu balasan..."
                stopRelayBtnRef?.visibility = View.GONE
                statusBannerBoxRef?.visibility = View.VISIBLE
            }
        }
    }

    private fun refreshMessagesIfChanged(force: Boolean = false) {
        val list = msgListRef ?: return
        val scroll = msgScrollRef ?: return
        val msgs = AppStore.getMiuseTalkMessages(this, activeRoomId)
        val textDigest = msgs.sumOf { it.text.length }
        val streamingCount = msgs.count { it.isStreaming }
        val lastHash = msgs.lastOrNull()?.text?.hashCode() ?: 0
        val sig = "$activeRoomId|${msgs.size}|${msgs.lastOrNull()?.id}|$textDigest|$lastHash|$streamingCount|${msgs.sumOf { it.pollVotes.values.sum() }}|${msgs.joinToString(",") { it.approvalStatus }}"
        if (!force && sig == lastRenderedSignature) return
        lastRenderedSignature = sig

        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val slotsByName = AppStore.getSlots(this).associateBy { it.name }
        val membersBySlot = AppStore.getRoomMembers(this, activeRoomId).associateBy { it.slotId }
        list.removeAllViews()

        msgs.forEach { m ->
            val isMe = m.sender == "Kamu"
            val senderRole = slotsByName[m.sender]?.let { membersBySlot[it.slotId]?.role }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ThemeEngine.glassCard(c, 16f, d).apply {
                    if (isMe) setColor(if (c.isDark) Color.parseColor("#CC2A1E56") else Color.parseColor("#CCEAE0FF"))
                }
                setPadding((12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (8 * d).toInt()
                    if (isMe) marginStart = (28 * d).toInt() else marginEnd = (16 * d).toInt()
                }
                setOnLongClickListener {
                    showMessageActionsDialog(m)
                    true
                }
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(TextView(this).apply {
                text = m.sender + (if (!senderRole.isNullOrBlank()) " · $senderRole" else "") + (if (m.isStreaming) " · ● mengetik..." else "")
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (m.sender == "Sistem Miuse") Color.parseColor("#0D9488") else c.accent)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            top.addView(TextView(this).apply { text = fmt.format(Date(m.timestamp)); textSize = 11f; setTextColor(c.textSecondary) })
            card.addView(top)

            card.addView(TextView(this).apply {
                text = highlightMentions(m.text, c.accent)
                textSize = 14f
                setTextColor(c.textPrimary)
                setPadding(0, (4 * d).toInt(), 0, (4 * d).toInt())
            })

            if (m.type == "poll" && m.pollOptions.isNotEmpty()) {
                val totalVotes = m.pollVotes.values.sum().coerceAtLeast(1)
                m.pollOptions.forEach { opt ->
                    val votes = m.pollVotes[opt] ?: 0
                    val pct = (votes * 100) / totalVotes
                    card.addView(TextView(this).apply {
                        text = "$opt  ($votes suara · $pct%)"
                        textSize = 13f
                        setTextColor(c.textPrimary)
                        background = ThemeEngine.pillDrawable(Color.parseColor("#226C4CE6"), c.cardStroke, 12f, d)
                        setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (5 * d).toInt() }
                        setOnClickListener { AppStore.votePoll(this@MiuseTalkActivity, m.id, opt); refreshMessagesIfChanged(force = true) }
                    })
                }
            }

            if (m.type == "approval") {
                val stTxt = when (m.approvalStatus) {
                    "APPROVED_AUTO" -> "✓ Disetujui Otomatis (Mode Auto Approve)"
                    "APPROVED" -> "✓ Disetujui"
                    "REJECTED" -> "✕ Ditolak"
                    else -> "Menunggu"
                }
                card.addView(TextView(this).apply {
                    text = stTxt
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (m.approvalStatus == "REJECTED") Color.parseColor("#DC2626") else Color.parseColor("#0D9488"))
                    setPadding(0, (4 * d).toInt(), 0, (4 * d).toInt())
                })
                if (m.approvalStatus == "PENDING") {
                    val btnRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                    btnRow.addView(TextView(this).apply {
                        text = "Setuju"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
                        background = ThemeEngine.pillDrawable(Color.parseColor("#0D9488"), Color.TRANSPARENT, 14f, d)
                        setPadding((16 * d).toInt(), (7 * d).toInt(), (16 * d).toInt(), (7 * d).toInt())
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (8 * d).toInt() }
                        setOnClickListener { AppStore.updateApprovalStatus(this@MiuseTalkActivity, m.id, "APPROVED"); refreshMessagesIfChanged(force = true) }
                    })
                    btnRow.addView(TextView(this).apply {
                        text = "Tolak"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
                        background = ThemeEngine.pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT, 14f, d)
                        setPadding((16 * d).toInt(), (7 * d).toInt(), (16 * d).toInt(), (7 * d).toInt())
                        setOnClickListener { AppStore.updateApprovalStatus(this@MiuseTalkActivity, m.id, "REJECTED"); refreshMessagesIfChanged(force = true) }
                    })
                    card.addView(btnRow)
                }
            }

            if (m.type == "skill") {
                card.addView(TextView(this).apply { text = "Paket Skill: ${m.skillTitle}"; textSize = 13f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
                card.addView(TextView(this).apply {
                    text = "Unduh Skill (.json)"
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(c.primaryPillText)
                    gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(c.primaryPill, Color.TRANSPARENT, 14f, d)
                    setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (6 * d).toInt() }
                    setOnClickListener { exportSkillFile(m.skillTitle, m.skillPayload) }
                })
            }

            list.addView(card)
        }
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    // ==================== TAB 2: STOK KONTEN ====================
    private fun renderStockTab() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        col.addView(
            UiKit.pillButton(this, "Tambah Stok Konten", MiuseIcon.PLUS, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 46, textSizeSp = 14f) {
                showAddStockDialog()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
            }
        )

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val items = AppStore.getContentStock(this)
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Belum ada stok konten.\nTambahkan konten untuk melacak progres dari Menunggu ACC sampai Sudah Tayang."
                textSize = 13f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setTextColor(c.textSecondary)
                setPadding((16 * d).toInt(), (36 * d).toInt(), (16 * d).toInt(), 0)
            })
        } else {
            items.forEach { item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = ThemeEngine.glassCard(c, 18f, d)
                    setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
                }
                card.addView(TextView(this).apply { text = item.title; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
                card.addView(TextView(this).apply { text = "Divisi: ${item.division} · PIC: ${item.assignee}"; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (3 * d).toInt(), 0, (8 * d).toInt()) })
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val label = when (item.status) {
                    "MENUNGGU_ACC" -> "Menunggu ACC"
                    "DISETUJUI" -> "Disetujui"
                    "DIJADWALKAN" -> "Dijadwalkan"
                    else -> "Sudah Tayang"
                }
                row.addView(TextView(this).apply {
                    text = label; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(c.badgeGreenText); gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(c.badgeGreenBg, Color.TRANSPARENT, 12f, d)
                    setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                })
                row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                if (item.status != "SUDAH_TAYANG") {
                    row.addView(TextView(this).apply {
                        text = "Lanjut Tahap →"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(c.accent)
                        setPadding((10 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt())
                        setOnClickListener { AppStore.advanceContentStock(this@MiuseTalkActivity, item.id); renderStockTab() }
                    })
                }
                card.addView(row)
                list.addView(card)
            }
        }
        scroll.addView(list)
        col.addView(scroll)
        contentHost.removeAllViews()
        contentHost.addView(col)
    }

    // ==================== TAB 3: SKILL ====================
    private fun renderSkillsTab() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        col.addView(
            UiKit.pillButton(this, "Transfer / Simpan Paket Skill", MiuseIcon.PLUS, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 46, textSizeSp = 14f) {
                showCreateSkillDialog()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
            }
        )

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val skills = AppStore.getSkills(this)
        if (skills.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Daftar Skill masih kosong.\nSemua paket skill yang pernah dikirim akan terkumpul rapi di sini."
                textSize = 13f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setTextColor(c.textSecondary)
                setPadding((16 * d).toInt(), (36 * d).toInt(), (16 * d).toInt(), 0)
            })
        } else {
            skills.forEach { sk ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = ThemeEngine.glassCard(c, 18f, d)
                    setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
                }
                card.addView(TextView(this).apply { text = sk.title; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
                card.addView(TextView(this).apply { text = "Divisi: ${sk.division} · Oleh: ${sk.author}\n${sk.payload.take(140)}"; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, (8 * d).toInt()) })
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                row.addView(TextView(this).apply {
                    text = "Unduh"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(c.primaryPillText); gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(c.primaryPill, Color.TRANSPARENT, 14f, d)
                    setPadding((16 * d).toInt(), (7 * d).toInt(), (16 * d).toInt(), (7 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (8 * d).toInt() }
                    setOnClickListener { exportSkillFile(sk.title, sk.payload) }
                })
                row.addView(TextView(this).apply {
                    text = "Salin"; textSize = 12f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
                    setPadding((16 * d).toInt(), (7 * d).toInt(), (16 * d).toInt(), (7 * d).toInt())
                    setOnClickListener {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(sk.title, sk.payload))
                        Toast.makeText(this@MiuseTalkActivity, "Skill disalin!", Toast.LENGTH_SHORT).show()
                    }
                })
                card.addView(row)
                list.addView(card)
            }
        }
        scroll.addView(list)
        col.addView(scroll)
        contentHost.removeAllViews()
        contentHost.addView(col)
    }

    // ==================== TAB 4: STATISTIK ====================
    private fun renderStatsTab() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 20f, d)
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
        }
        card.addView(TextView(this).apply { text = "Statistik Aktivitas Tim (7 Hari)"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); setPadding(0, 0, 0, (10 * d).toInt()) })
        val board = AppStore.getTeamActivityLeaderboard(this)
        if (board.isEmpty()) {
            card.addView(TextView(this).apply { text = "Belum ada aktivitas tercatat."; textSize = 13f; setTextColor(c.textSecondary) })
        } else {
            board.forEachIndexed { idx, (name, score) ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt()) }
                row.addView(TextView(this).apply { text = "#${idx + 1}  $name"; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                row.addView(TextView(this).apply { text = "$score aksi"; textSize = 13f; setTypeface(null, Typeface.BOLD); setTextColor(c.accent) })
                card.addView(row)
            }
        }
        col.addView(card)
        scroll.addView(col)
        contentHost.removeAllViews()
        contentHost.addView(scroll)
    }

    private fun highlightMentions(text: String, color: Int): SpannableString {
        val sp = SpannableString(text)
        Regex("@[A-Za-z0-9_]+").findAll(text).forEach { m ->
            sp.setSpan(StyleSpan(Typeface.BOLD), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            sp.setSpan(ForegroundColorSpan(color), m.range.first, m.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return sp
    }

    private fun exportRoomTranscript() {
        val msgs = AppStore.getMiuseTalkMessages(this, activeRoomId)
        if (msgs.isEmpty()) {
            Toast.makeText(this, "Belum ada pesan untuk diekspor.", Toast.LENGTH_SHORT).show()
            return
        }
        val roomName = AppStore.getMiuseTalkRooms(this).firstOrNull { it.id == activeRoomId }?.name ?: activeRoomId
        val fmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault())
        val md = buildString {
            append("# Notulen Diskusi Tim — $roomName\n")
            append("_Diekspor dari Miuse v5.0.0 pada ${fmt.format(Date())}_\n\n---\n\n")
            msgs.forEach { m ->
                append("### ${m.sender} (${fmt.format(Date(m.timestamp))})\n")
                append("${m.text}\n\n")
            }
        }
        try {
            val safe = roomName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "tim" }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                ?.takeIf { it.exists() || it.mkdirs() }
                ?: getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: filesDir
            val file = File(dir, "Miuse_Notulen_${safe}_${stamp}.md")
            file.writeText(md, Charsets.UTF_8)
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Notulen $roomName", md))
            Toast.makeText(this, "Notulen tersimpan (${file.name}) & disalin!", Toast.LENGTH_LONG).show()
        } catch (_: Throwable) {
            val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
            val file = File(dir, "Miuse_Notulen_${System.currentTimeMillis()}.md")
            file.writeText(md, Charsets.UTF_8)
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Notulen $roomName", md))
            Toast.makeText(this, "Notulen disalin & disimpan ke ${file.name}!", Toast.LENGTH_LONG).show()
        }
    }

    private fun showMessageActionsDialog(m: MiuseTalkMessage) {
        val roomName = AppStore.getMiuseTalkRooms(this).firstOrNull { it.id == activeRoomId }?.name ?: "Umum"
        AlertDialog.Builder(this)
            .setTitle("Aksi Pesan (${m.sender})")
            .setItems(arrayOf("Salin Teks", "→ Jadikan Stok Konten", "→ Simpan ke Daftar Skill", "→ Simpan ke Pustaka Prompt")) { _, which ->
                when (which) {
                    0 -> {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("pesan_${m.sender}", m.text))
                        Toast.makeText(this, "Pesan disalin!", Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        val autoStatus = if (AppStore.getSettings(this).autoApproveMaster) "DISETUJUI" else "MENUNGGU_ACC"
                        AppStore.addContentStock(
                            this,
                            ContentStockItem(
                                id = UUID.randomUUID().toString(),
                                title = m.text.lines().firstOrNull()?.take(60)?.ifBlank { "Konten dari ${m.sender}" } ?: "Konten Tim",
                                division = roomName,
                                assignee = m.sender,
                                status = autoStatus
                            )
                        )
                        Toast.makeText(this, "Disimpan ke tab Stok Konten!", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        val title = m.text.lines().firstOrNull()?.take(48)?.ifBlank { "Skill ${m.sender}" } ?: "Skill Tim"
                        AppStore.addSkill(this, SkillItem(UUID.randomUUID().toString(), title, roomName, m.sender, m.text))
                        Toast.makeText(this, "Disimpan ke tab Skill!", Toast.LENGTH_SHORT).show()
                    }
                    3 -> {
                        val title = m.text.lines().firstOrNull()?.take(48)?.ifBlank { "Prompt ${m.sender}" } ?: "Prompt Tim"
                        AppStore.upsertPromptTemplate(this, PromptTemplate(UUID.randomUUID().toString(), title, "Tim", m.text, false))
                        Toast.makeText(this, "Disimpan ke Pustaka Prompt!", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .show()
    }

    private fun exportSkillFile(title: String, payload: String) {
        try {
            val safe = title.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "skill" }
            val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
            val file = File(dir, "${safe}_${System.currentTimeMillis()}.json")
            file.writeText(org.json.JSONObject().put("title", title).put("payload", payload).toString())
            Toast.makeText(this, "Skill diunduh: ${file.name}", Toast.LENGTH_LONG).show()
        } catch (e: Throwable) {
            Toast.makeText(this, "Gagal ekspor: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAddRoomDialog(onCreated: () -> Unit) {
        val box = EditText(this).apply { hint = "Nama Divisi baru (mis. Divisi TikTok)" }
        AlertDialog.Builder(this)
            .setTitle("Buat Ruangan Divisi")
            .setView(box)
            .setPositiveButton("Buat") { _, _ ->
                val name = box.text.toString().trim()
                if (name.isNotBlank()) { AppStore.addMiuseTalkRoom(this, name, name); onCreated() }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCreatePollDialog() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 12) }
        val q = EditText(this).apply { hint = "Pertanyaan polling..." }
        val o1 = EditText(this).apply { hint = "Opsi 1 (mis. Gas sekarang)" }
        val o2 = EditText(this).apply { hint = "Opsi 2 (mis. Jadwalkan besok)" }
        layout.addView(q); layout.addView(o1); layout.addView(o2)
        AlertDialog.Builder(this)
            .setTitle("Buat Polling Tim")
            .setView(layout)
            .setPositiveButton("Kirim") { _, _ ->
                val opts = listOf(o1.text.toString().trim(), o2.text.toString().trim()).filter { it.isNotBlank() }
                if (q.text.isNotBlank() && opts.isNotEmpty()) {
                    AppStore.addMiuseTalkMessage(this, MiuseTalkMessage(UUID.randomUUID().toString(), activeRoomId, "Kamu", q.text.toString().trim(), type = "poll", pollOptions = opts))
                    refreshMessagesIfChanged(force = true)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCreateApprovalDialog() {
        val box = EditText(this).apply { hint = "Deskripsi permintaan izin..." }
        val autoOn = AppStore.getSettings(this).autoApproveMaster
        AlertDialog.Builder(this)
            .setTitle("Kartu Izin (Auto Approve: ${if (autoOn) "AKTIF" else "MANUAL"})")
            .setView(box)
            .setPositiveButton("Kirim") { _, _ ->
                val txt = box.text.toString().trim()
                if (txt.isNotBlank()) {
                    AppStore.addMiuseTalkMessage(
                        this,
                        MiuseTalkMessage(
                            id = UUID.randomUUID().toString(),
                            roomId = activeRoomId,
                            sender = "Miuse Agent",
                            text = txt,
                            type = "approval",
                            approvalStatus = if (autoOn) "APPROVED_AUTO" else "PENDING"
                        )
                    )
                    refreshMessagesIfChanged(force = true)
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showCreateSkillDialog() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 12) }
        val title = EditText(this).apply { hint = "Nama Paket Skill" }
        val payload = EditText(this).apply { hint = "Isi prompt / instruksi / konfigurasi skill..." }
        layout.addView(title); layout.addView(payload)
        AlertDialog.Builder(this)
            .setTitle("Transfer Paket Skill")
            .setView(layout)
            .setPositiveButton("Kirim & Simpan") { _, _ ->
                val t = title.text.toString().trim()
                val p = payload.text.toString().trim()
                if (t.isNotBlank()) {
                    AppStore.addSkill(this, SkillItem(UUID.randomUUID().toString(), t, activeRoomId, "Kamu", p))
                    AppStore.addMiuseTalkMessage(this, MiuseTalkMessage(UUID.randomUUID().toString(), activeRoomId, "Kamu", "Mengirim paket skill baru ke tim", type = "skill", skillTitle = t, skillPayload = p))
                    if (activeTab == 0) refreshMessagesIfChanged(force = true) else renderActiveTab()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showAddStockDialog() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 24, 48, 12) }
        val title = EditText(this).apply { hint = "Judul konten..." }
        val div = EditText(this).apply { hint = "Divisi (mis. Konten)" }
        val pic = EditText(this).apply { hint = "Akun / PIC (mis. miu)" }
        layout.addView(title); layout.addView(div); layout.addView(pic)
        AlertDialog.Builder(this)
            .setTitle("Tambah Stok Konten")
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                if (title.text.isNotBlank()) {
                    val autoStatus = if (AppStore.getSettings(this).autoApproveMaster) "DISETUJUI" else "MENUNGGU_ACC"
                    AppStore.addContentStock(this, ContentStockItem(UUID.randomUUID().toString(), title.text.toString().trim(), div.text.toString().trim().ifBlank { "Konten" }, pic.text.toString().trim().ifBlank { "Akun 1" }, autoStatus))
                    renderStockTab()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
