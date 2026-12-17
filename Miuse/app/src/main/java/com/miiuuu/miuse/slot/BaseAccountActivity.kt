package com.miiuuu.miuse.slot

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.PowerManager
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.MainActivity
import com.miiuuu.miuse.R
import com.miiuuu.miuse.broadcast.BroadcastActivity
import com.miiuuu.miuse.data.*
import com.miiuuu.miuse.miusetalk.MiuseTalkActivity
import com.miiuuu.miuse.network.ProxyHelper
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseIconView
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.MotionKit
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.tabs.AutoApproveSettingsActivity
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID

abstract class BaseAccountActivity : AppCompatActivity() {

    abstract val fixedSlotId: Int
    protected var activeSlotId: Int = 1

    companion object {
        private const val VIEW_MODE_MUSE = 0
        private const val VIEW_MODE_BROWSER = 1
        private const val VIEW_MODE_SPLIT = 2

        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private const val IOS_UA =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1"
    }

    private data class AgentCommand(val cmd: String, val arg: String)

    private var currentViewMode = VIEW_MODE_MUSE
    private var defaultMobileUa: String = ""

    // Browser Agent state
    private var isBrowserAgentActive = false
    private var agentGoal = ""
    private var agentStepCount = 0
    private var agentMaxSteps = 15
    private var agentSeqId = 0

    // Native Kotlin Miuse Talk Watcher (immune to Chromium background JS timer throttling)
    private var talkWatchActive = false
    private var talkWatchRoomId = "general"
    private var talkWatchReqId = ""
    private var talkWatchTicks = 0
    private var talkWatchSawWorking = false
    private var talkWatchLastStreamed = ""
    private var talkWatchLastCand = ""
    private var talkWatchStableCount = 0
    private var talkWatchRunnable: Runnable? = null

    // UI References
    private lateinit var rootFrame: FrameLayout
    private lateinit var safeAreaCol: LinearLayout
    private lateinit var chatHeaderBar: LinearLayout
    private lateinit var chatHeaderExpandRow: LinearLayout
    private lateinit var chatHeaderNameTv: TextView
    private lateinit var chatHeaderSubTv: TextView
    private lateinit var chatHeaderUsagePill: TextView
    private lateinit var chatHeaderVmChip: TextView
    private lateinit var chatHeaderMetaBtn: TextView
    private lateinit var chatHeaderCollapseBtn: TextView
    private var chatHeaderCollapsed = false
    private lateinit var browserPanel: LinearLayout
    private lateinit var browserUrlEdit: EditText
    private lateinit var browserProgress: ProgressBar
    private lateinit var browserTabStrip: LinearLayout
    private lateinit var browserTabHost: FrameLayout
    private lateinit var bookmarkRow: LinearLayout
    private val browserTabs = mutableListOf<WebView>()
    private var activeBrowserTabIdx = 0
    private lateinit var browserWebView: WebView
    private lateinit var agentToggleChip: TextView
    private lateinit var badgeToggleChip: TextView
    private lateinit var desktopModeChip: TextView
    private lateinit var splitToggleChip: TextView
    private lateinit var agentStatusBar: LinearLayout
    private lateinit var agentStatusText: TextView
    private lateinit var splitDivider: View
    private lateinit var museContainer: FrameLayout
    private lateinit var webView: AlwaysActiveWebView
    private lateinit var loadingOverlay: FrameLayout
    private lateinit var floatingHandle: LinearLayout
    private lateinit var handleTokenBadge: TextView
    private lateinit var handleAutoDot: View
    private lateinit var liveApproveHud: TextView
    private lateinit var lowTokenBanner: LinearLayout
    private lateinit var lowTokenBannerText: TextView
    private var quickModalOverlay: FrameLayout? = null

    // Session state
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBroadcastMessage: String? = null
    private var pendingTalkMessage: Triple<String, String, String>? = null
    private var pendingAgentGoal: String? = null
    private var pendingSyncUsage = false
    private var autoReturnToTalk = false
    private var lowTokenDismissed = false
    private var wasLoggedInSession = false
    private var autoSyncUsageTriggered = false
    private var errorRetryCount = 0
    private var sessionApproveCount = 0
    private var lastTailSig: String = ""
    private var hasLoadedOnce = false
    private var browserHasLoadedOnce = false
    private var wakeLock: PowerManager.WakeLock? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private val probeRunnable = object : Runnable {
        override fun run() {
            AppStore.recordSlotHeartbeat(this@BaseAccountActivity, activeSlotId)
            if (::webView.isInitialized) {
                webView.resumeTimers()
                webView.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null)
                injectAutoApprove()
                injectBrowserBridge()
                saveCurrentCookies()
            }
            mainHandler.postDelayed(this, 4500L)
        }
    }

    private val hideHudRunnable = Runnable {
        if (::liveApproveHud.isInitialized) {
            liveApproveHud.animate().alpha(0f).setDuration(220L).withEndAction {
                liveApproveHud.visibility = View.GONE
            }.start()
        }
    }

    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val cb = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        val data = res.data
        val uris = mutableListOf<Uri>()
        if (res.resultCode == RESULT_OK && data != null) {
            val clip = data.clipData
            if (clip != null) {
                for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
            } else {
                data.data?.let { uris.add(it) }
            }
        }
        cb.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    private val slotReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val targetId = intent?.getIntExtra(SlotLauncher.EXTRA_SLOT_ID, -1) ?: -1
            if (targetId != activeSlotId && targetId != 0) return
            when (intent?.action) {
                SlotLauncher.ACTION_KILL_SLOT -> {
                    cleanupAllResources()
                    AppStore.updateSlot(this@BaseAccountActivity, activeSlotId) { it.copy(isWarm = false) }
                    finishAndRemoveTask()
                }
                SlotLauncher.ACTION_BROADCAST_SEND -> {
                    val msg = intent.getStringExtra(SlotLauncher.EXTRA_BROADCAST_MESSAGE).orEmpty()
                    if (msg.isNotBlank()) executeBroadcastSend(msg)
                }
                SlotLauncher.ACTION_MIUSETALK_PROMPT -> {
                    val msg = intent.getStringExtra(SlotLauncher.EXTRA_TALK_MESSAGE).orEmpty()
                    val roomId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_ROOM_ID) ?: "general"
                    val reqId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_REQ_ID) ?: UUID.randomUUID().toString()
                    if (msg.isNotBlank()) executeMiuseTalkPrompt(roomId, reqId, msg)
                }
                SlotLauncher.ACTION_MIUSETALK_PULL_LAST -> {
                    val roomId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_ROOM_ID) ?: "general"
                    executePullLastReply(roomId)
                }
                SlotLauncher.ACTION_SYNC_USAGE -> executeActiveUsageSync()
                SlotLauncher.ACTION_OPEN_BROWSER -> {
                    val url = intent.getStringExtra(SlotLauncher.EXTRA_BROWSER_URL).orEmpty()
                    openInAppBrowser(url, preferSplit = true)
                }
                SlotLauncher.ACTION_RELOAD_PROXY -> {
                    ProxyHelper.applyForSlot(this@BaseAccountActivity, activeSlotId) {
                        runOnUiThread {
                            if (::webView.isInitialized) webView.reload()
                            browserTabs.forEach { it.reload() }
                        }
                    }
                }
                SlotLauncher.ACTION_WARMUP_PING -> executeSilentWarmupPing()
                SlotLauncher.ACTION_CLEAR_CACHE -> executeClearCacheKeepCookies()
                SlotLauncher.ACTION_APPLY_UA -> applySlotUserAgent()
                SlotLauncher.ACTION_RUN_AGENT_GOAL -> {
                    val bUrl = intent.getStringExtra(SlotLauncher.EXTRA_BROWSER_URL).orEmpty()
                    val goal = intent.getStringExtra(SlotLauncher.EXTRA_AGENT_GOAL).orEmpty()
                    if (bUrl.isNotBlank()) openInAppBrowser(bUrl, preferSplit = true)
                    if (goal.isNotBlank()) startBrowserAgent(goal)
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeSlotId = intent.getIntExtra(SlotLauncher.EXTRA_SLOT_ID, fixedSlotId).takeIf { it > 0 } ?: fixedSlotId.coerceAtLeast(1)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        val slot = AppStore.getSlot(this, activeSlotId)
        val slotName = slot?.name ?: "Akun $activeSlotId"
        @Suppress("DEPRECATION")
        setTaskDescription(ActivityManager.TaskDescription(slotName))

        AppStore.recordSessionOpen(this, activeSlotId)
        AppStore.recordSlotHeartbeat(this, activeSlotId)
        pendingBroadcastMessage = intent.getStringExtra(SlotLauncher.EXTRA_BROADCAST_MESSAGE)
        pendingSyncUsage = intent.getBooleanExtra(SlotLauncher.EXTRA_SYNC_USAGE_NOW, false)
        autoReturnToTalk = intent.getBooleanExtra(SlotLauncher.EXTRA_AUTO_RETURN, false)
        pendingAgentGoal = intent.getStringExtra(SlotLauncher.EXTRA_AGENT_GOAL)

        val tMsg = intent.getStringExtra(SlotLauncher.EXTRA_TALK_MESSAGE)
        if (!tMsg.isNullOrBlank()) {
            val rId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_ROOM_ID) ?: "general"
            val qId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_REQ_ID) ?: UUID.randomUUID().toString()
            pendingTalkMessage = Triple(rId, qId, tMsg)
        }

        val filter = IntentFilter().apply {
            addAction(SlotLauncher.ACTION_KILL_SLOT)
            addAction(SlotLauncher.ACTION_BROADCAST_SEND)
            addAction(SlotLauncher.ACTION_MIUSETALK_PROMPT)
            addAction(SlotLauncher.ACTION_MIUSETALK_PULL_LAST)
            addAction(SlotLauncher.ACTION_SYNC_USAGE)
            addAction(SlotLauncher.ACTION_OPEN_BROWSER)
            addAction(SlotLauncher.ACTION_RELOAD_PROXY)
            addAction(SlotLauncher.ACTION_WARMUP_PING)
            addAction(SlotLauncher.ACTION_CLEAR_CACHE)
            addAction(SlotLauncher.ACTION_APPLY_UA)
            addAction(SlotLauncher.ACTION_RUN_AGENT_GOAL)
        }
        ContextCompat.registerReceiver(this, slotReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        if (AppStore.getSettings(this).keepSlotsAlive) {
            try {
                ContextCompat.startForegroundService(this, Intent(this, SlotLauncher.keepAliveServiceFor(activeSlotId)))
            } catch (_: Throwable) {}
        }
        if (AppStore.getSettings(this).keepScreenOnActive) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        buildUi(slotName)
        ProxyHelper.applyForSlot(this, activeSlotId) {
            runOnUiThread {
                val targetUrl = AppStore.getSlot(this, activeSlotId)?.url?.ifBlank { "https://muse.ai" } ?: "https://muse.ai"
                webView.loadUrl(targetUrl)

                if (intent.getBooleanExtra(SlotLauncher.EXTRA_OPEN_BROWSER_FIRST, false)) {
                    val bUrl = intent.getStringExtra(SlotLauncher.EXTRA_BROWSER_URL).orEmpty()
                    openInAppBrowser(bUrl, preferSplit = true)
                }
            }
        }
        mainHandler.postDelayed(probeRunnable, 4500L)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(SlotLauncher.EXTRA_AUTO_RETURN, false)) autoReturnToTalk = true
        val msg = intent.getStringExtra(SlotLauncher.EXTRA_BROADCAST_MESSAGE)
        if (!msg.isNullOrBlank()) {
            if (hasLoadedOnce) executeBroadcastSend(msg) else pendingBroadcastMessage = msg
        }
        val tMsg = intent.getStringExtra(SlotLauncher.EXTRA_TALK_MESSAGE)
        if (!tMsg.isNullOrBlank()) {
            val rId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_ROOM_ID) ?: "general"
            val qId = intent.getStringExtra(SlotLauncher.EXTRA_TALK_REQ_ID) ?: UUID.randomUUID().toString()
            if (hasLoadedOnce) executeMiuseTalkPrompt(rId, qId, tMsg) else pendingTalkMessage = Triple(rId, qId, tMsg)
        }
        if (intent.getBooleanExtra(SlotLauncher.EXTRA_OPEN_BROWSER_FIRST, false)) {
            val bUrl = intent.getStringExtra(SlotLauncher.EXTRA_BROWSER_URL).orEmpty()
            openInAppBrowser(bUrl, preferSplit = true)
        }
        val newGoal = intent.getStringExtra(SlotLauncher.EXTRA_AGENT_GOAL)
        if (!newGoal.isNullOrBlank()) {
            if (hasLoadedOnce) startBrowserAgent(newGoal) else pendingAgentGoal = newGoal
        }
        if (intent.getBooleanExtra(SlotLauncher.EXTRA_SYNC_USAGE_NOW, false)) {
            if (hasLoadedOnce) executeActiveUsageSync() else pendingSyncUsage = true
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun buildUi(slotName: String) {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        rootFrame = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }

        safeAreaCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(safeAreaCol) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom)
            insets
        }

        // ==================== 0. COLLAPSIBLE NATIVE CHAT HEADER (v5.1.0) ====================
        val initSlot = AppStore.getSlot(this, activeSlotId)
        val initSettings = AppStore.getSettings(this)
        val headerBg = if (c.isDark) Color.parseColor("#111B2E") else Color.parseColor("#F4F8FD")
        val headerStroke = if (c.isDark) Color.parseColor("#2E38BDF8") else Color.parseColor("#D8E4F2")

        chatHeaderBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(headerBg)
            setPadding((12 * d).toInt(), (7 * d).toInt(), (10 * d).toInt(), (7 * d).toInt())
            visibility = if (initSettings.showNativeChatHeader) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val hTopRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val hAccentBar = View(this).apply {
            val colHex = initSlot?.cardColorHex?.ifBlank { "" }.orEmpty()
            val accentInt = try { if (colHex.isNotBlank()) Color.parseColor(colHex) else c.accent } catch (_: Throwable) { c.accent }
            background = ThemeEngine.pillDrawable(accentInt, Color.TRANSPARENT, 4f, d)
            layoutParams = LinearLayout.LayoutParams((4 * d).toInt(), (28 * d).toInt()).apply { marginEnd = (9 * d).toInt() }
        }
        hTopRow.addView(hAccentBar)

        val hInfoCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (6 * d).toInt() }
        }
        chatHeaderNameTv = TextView(this).apply {
            text = slotName
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            maxLines = 1
        }
        chatHeaderSubTv = TextView(this).apply {
            text = ""
            textSize = 10.5f
            setTextColor(c.textSecondary)
            maxLines = 1
        }
        hInfoCol.addView(chatHeaderNameTv)
        hInfoCol.addView(chatHeaderSubTv)
        hTopRow.addView(hInfoCol)

        chatHeaderUsagePill = TextView(this).apply {
            text = "Used —"
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.accent, Color.TRANSPARENT, 10f, d)
            setPadding((9 * d).toInt(), (4 * d).toInt(), (9 * d).toInt(), (4 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            setOnClickListener {
                UiKit.haptic(this)
                executeActiveUsageSync()
                Toast.makeText(this@BaseAccountActivity, "Mengecek kuota terbaru...", Toast.LENGTH_SHORT).show()
            }
        }
        hTopRow.addView(chatHeaderUsagePill)

        chatHeaderCollapseBtn = TextView(this).apply {
            text = "▲"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textSecondary)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.cardBg, headerStroke, 10f, d)
            setPadding((8 * d).toInt(), (4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt())
            setOnClickListener {
                UiKit.haptic(this)
                chatHeaderCollapsed = !chatHeaderCollapsed
                chatHeaderExpandRow.visibility = if (chatHeaderCollapsed) View.GONE else View.VISIBLE
                chatHeaderCollapseBtn.text = if (chatHeaderCollapsed) "▼" else "▲"
            }
        }
        hTopRow.addView(chatHeaderCollapseBtn)
        chatHeaderBar.addView(hTopRow)

        chatHeaderExpandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (7 * d).toInt(), 0, (1 * d).toInt())
        }
        fun hdrChip(lbl: String, fill: Int, fg: Int, onClick: () -> Unit) = TextView(this).apply {
            text = lbl
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(fg)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(fill, headerStroke, 11f, d)
            setPadding((9 * d).toInt(), (5 * d).toInt(), (9 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            setOnClickListener {
                UiKit.haptic(this)
                onClick()
            }
        }

        chatHeaderExpandRow.addView(hdrChip("Monitor", c.cardBg, c.textPrimary) {
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("open_tab", 1)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        })

        chatHeaderMetaBtn = hdrChip("Save Meta", c.cardBg, Color.parseColor("#0D9488")) {
            saveCurrentCookies()
            AppStore.updateSlot(this, activeSlotId) {
                it.copy(accountTag = "meta", savedMetaTs = System.currentTimeMillis())
            }
            SlotLauncher.notifySlotUpdated(this, activeSlotId)
            refreshNativeChatHeader()
            showApproveHud("✓ Sesi Meta & Cookie tersimpan!")
        }
        chatHeaderExpandRow.addView(chatHeaderMetaBtn)

        chatHeaderVmChip = hdrChip("VM ID", c.accentSoft, c.accent) {
            val vm = AppStore.getSlot(this, activeSlotId)?.vmId.orEmpty()
            if (vm.isNotBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("vm_id", vm))
                Toast.makeText(this, "VM ID disalin: $vm", Toast.LENGTH_SHORT).show()
            }
        }.apply { visibility = View.GONE }
        chatHeaderExpandRow.addView(chatHeaderVmChip)

        chatHeaderExpandRow.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        chatHeaderExpandRow.addView(TextView(this).apply {
            text = "Auto"
            textSize = 10.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textSecondary)
            setPadding(0, 0, (5 * d).toInt(), 0)
        })
        val initAuto = initSettings.autoApproveMaster && (initSlot?.autoApproveEnabled ?: true)
        chatHeaderExpandRow.addView(MiuseSwitch(this, initAuto, Color.parseColor("#0D9488"), Color.parseColor("#886A6288")) { on ->
            AppStore.updateSlot(this, activeSlotId) { it.copy(autoApproveEnabled = on) }
            injectAutoApprove()
            Toast.makeText(this, if (on) "Auto-approve: ON" else "Auto-approve: OFF", Toast.LENGTH_SHORT).show()
        })
        chatHeaderBar.addView(chatHeaderExpandRow)
        safeAreaCol.addView(chatHeaderBar)
        safeAreaCol.addView(View(this).apply {
            setBackgroundColor(headerStroke)
            visibility = if (initSettings.showNativeChatHeader) View.VISIBLE else View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (1 * d).toInt())
        })

        // ==================== 1. MULTI-TAB IN-APP BROWSER PANEL ====================
        browserPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8F6FF"))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val urlBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#EFEAFC"))
            setPadding((6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt())
        }

        fun navIconBtn(icon: MiuseIcon, onClick: () -> Unit): FrameLayout {
            return FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()).apply { marginEnd = (2 * d).toInt() }
                isClickable = true
                setOnClickListener {
                    UiKit.haptic(this)
                    onClick()
                }
                addView(MiuseIconView(this@BaseAccountActivity, icon, Color.parseColor("#1D163A"), strokeDp = 1.9f).apply {
                    layoutParams = FrameLayout.LayoutParams((17 * d).toInt(), (17 * d).toInt()).apply { gravity = Gravity.CENTER }
                })
            }
        }

        urlBar.addView(navIconBtn(MiuseIcon.BACK) {
            if (::browserWebView.isInitialized && browserWebView.canGoBack()) browserWebView.goBack()
        })
        urlBar.addView(navIconBtn(MiuseIcon.FORWARD) {
            if (::browserWebView.isInitialized && browserWebView.canGoForward()) browserWebView.goForward()
        })
        urlBar.addView(navIconBtn(MiuseIcon.REFRESH) {
            if (::browserWebView.isInitialized) browserWebView.reload()
        })

        browserUrlEdit = EditText(this).apply {
            hint = "Ketik URL (mis. pr.social)"
            setText(AppStore.getSlot(this@BaseAccountActivity, activeSlotId)?.lastBrowserUrl ?: "https://pr.social")
            textSize = 13f
            setTextColor(Color.parseColor("#1D163A"))
            setHintTextColor(Color.parseColor("#6E678A"))
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_GO
            background = ThemeEngine.pillDrawable(Color.WHITE, Color.parseColor("#556C4CE6"), 16f, d)
            setPadding((10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(0, (34 * d).toInt(), 1f).apply {
                marginStart = (2 * d).toInt()
                marginEnd = (6 * d).toInt()
            }
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    loadBrowserInput(text.toString())
                    true
                } else false
            }
        }
        urlBar.addView(browserUrlEdit)

        splitToggleChip = TextView(this).apply {
            text = "Split"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.parseColor("#6C4CE6"), Color.TRANSPARENT, 12f, d)
            setPadding((9 * d).toInt(), (6 * d).toInt(), (9 * d).toInt(), (6 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (4 * d).toInt() }
            setOnClickListener {
                UiKit.haptic(this)
                setViewMode(if (currentViewMode == VIEW_MODE_SPLIT) VIEW_MODE_BROWSER else VIEW_MODE_SPLIT)
            }
        }
        urlBar.addView(splitToggleChip)

        // Clean close: ONLY hides browser panel & stops agent (NEVER destroys tabs or kills talk watcher!)
        urlBar.addView(navIconBtn(MiuseIcon.CLOSE_X) {
            stopBrowserAgent(silent = true)
            setViewMode(VIEW_MODE_MUSE)
        })
        browserPanel.addView(urlBar)

        // Bridge & Custom Bookmarks Strip
        val bridgeScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.parseColor("#F5F2FF"))
            setPadding((8 * d).toInt(), (4 * d).toInt(), (8 * d).toInt(), (5 * d).toInt())
        }
        val bridgeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

        fun actionPill(label: String, fill: Int, fg: Int, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(fg)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(fill, Color.parseColor("#336C4CE6"), 12f, d)
                setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    UiKit.haptic(this)
                    onClick()
                }
            }
        }

        agentToggleChip = actionPill("▶ Kontrol Muse", Color.parseColor("#0D9488"), Color.WHITE) {
            if (isBrowserAgentActive) stopBrowserAgent(silent = false) else showStartAgentDialog()
        }
        bridgeRow.addView(agentToggleChip)

        bridgeRow.addView(actionPill("Kirim ke Muse", Color.parseColor("#1E1542"), Color.WHITE) {
            sendBrowserPageContextToMuse()
        })

        val showBadgesInit = AppStore.getSettings(this).inAppBrowserShowBadges
        badgeToggleChip = actionPill(if (showBadgesInit) "#Label: ON" else "#Label: OFF", Color.WHITE, Color.parseColor("#1D163A")) {
            val st = AppStore.getSettings(this@BaseAccountActivity)
            val next = !st.inAppBrowserShowBadges
            AppStore.saveSettings(this@BaseAccountActivity, st.copy(inAppBrowserShowBadges = next))
            badgeToggleChip.text = if (next) "#Label: ON" else "#Label: OFF"
            if (!next) browserWebView.evaluateJavascript(AutoApproveJsEngine.CLEAR_BROWSER_BADGES_JS, null)
            else browserWebView.evaluateJavascript(AutoApproveJsEngine.buildIndexBrowserDomScript(true), null)
        }
        bridgeRow.addView(badgeToggleChip)

        val isDesk = AppStore.getSettings(this).inAppBrowserDesktopMode
        desktopModeChip = actionPill(if (isDesk) "Desktop" else "Mobile", Color.WHITE, Color.parseColor("#1D163A")) {
            val st = AppStore.getSettings(this@BaseAccountActivity)
            val next = !st.inAppBrowserDesktopMode
            AppStore.saveSettings(this@BaseAccountActivity, st.copy(inAppBrowserDesktopMode = next))
            applyBrowserUserAgent(next)
            desktopModeChip.text = if (next) "Desktop" else "Mobile"
            browserWebView.reload()
        }
        bridgeRow.addView(desktopModeChip)

        bridgeRow.addView(actionPill("+ Bookmark", Color.WHITE, Color.parseColor("#0D9488")) {
            saveCurrentPageAsBookmark()
        })
        bridgeRow.addView(actionPill("Cache", Color.WHITE, Color.parseColor("#D97706")) {
            executeClearCacheKeepCookies()
        })
        bookmarkRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bridgeRow.addView(bookmarkRow)
        bridgeScroll.addView(bridgeRow)
        browserPanel.addView(bridgeScroll)
        renderBrowserBookmarks()

        // Multi-Tab Strip
        val tabStripScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(Color.parseColor("#EAE3FA"))
            setPadding((6 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt())
        }
        browserTabStrip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        tabStripScroll.addView(browserTabStrip)
        browserPanel.addView(tabStripScroll)

        // Live Agent Status Bar
        agentStatusBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.parseColor("#E6FAF4"))
            setPadding((10 * d).toInt(), (6 * d).toInt(), (8 * d).toInt(), (6 * d).toInt())
            visibility = View.GONE
        }
        agentStatusText = TextView(this).apply {
            text = "Agent siap..."
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F766E"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        agentStatusBar.addView(agentStatusText)
        agentStatusBar.addView(TextView(this).apply {
            text = "Stop"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT, 10f, d)
            setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
            setOnClickListener { stopBrowserAgent(silent = false) }
        })
        browserPanel.addView(agentStatusBar)

        browserProgress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (3 * d).toInt())
        }
        browserPanel.addView(browserProgress)

        browserTabHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        browserPanel.addView(browserTabHost)
        val firstTab = createBrowserTabWebView(isDesk)
        browserTabs.add(firstTab)
        browserTabHost.addView(firstTab)
        browserWebView = firstTab
        activeBrowserTabIdx = 0
        renderBrowserTabStrip()
        safeAreaCol.addView(browserPanel)

        splitDivider = View(this).apply {
            setBackgroundColor(Color.parseColor("#6C4CE6"))
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (3 * d).toInt())
        }
        safeAreaCol.addView(splitDivider)

        // ==================== 2. MUSE AI ALWAYS-ACTIVE WEBVIEW ====================
        museContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        webView = AlwaysActiveWebView(this).apply {
            applyIsolatedWebViewProfile(this, activeSlotId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                mediaPlaybackRequiresUserGesture = false
                javaScriptCanOpenWindowsAutomatically = true
                setSupportMultipleWindows(true)
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                defaultMobileUa = userAgentString.replace("; wv", "")
                userAgentString = resolveSlotUserAgent(defaultMobileUa)
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            addJavascriptInterface(JsBridge(), "MiuseBridge")

            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    view?.evaluateJavascript(AutoApproveJsEngine.ALWAYS_VISIBLE_JS, null)
                    view?.evaluateJavascript(AutoApproveJsEngine.TOKEN_NETWORK_SNIFFER_JS, null)
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true && AppStore.getSettings(this@BaseAccountActivity).autoReloadOnError && errorRetryCount < 3) {
                        errorRetryCount++
                        showApproveHud("↻ Koneksi terputus — muat ulang ($errorRetryCount/3)...", isWarning = true)
                        mainHandler.postDelayed({
                            if (!isFinishing && ::webView.isInitialized) webView.reload()
                        }, 3000L)
                    }
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val u = request?.url?.toString().orEmpty()
                    if (isExternalBrowserTarget(u) && AppStore.getSettings(this@BaseAccountActivity).inAppBrowserAutoOpen) {
                        openInAppBrowser(u, preferSplit = true)
                        return true
                    }
                    return false
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    hasLoadedOnce = true
                    errorRetryCount = 0
                    loadingOverlay.visibility = View.GONE
                    view?.evaluateJavascript(AutoApproveJsEngine.ALWAYS_VISIBLE_JS, null)
                    view?.evaluateJavascript(AutoApproveJsEngine.TOKEN_NETWORK_SNIFFER_JS, null)
                    view?.evaluateJavascript(AutoApproveJsEngine.BASE_ENHANCEMENTS_JS, null)
                    injectAutoApprove()
                    injectBrowserBridge()
                    view?.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null)
                    view?.evaluateJavascript(AutoApproveJsEngine.SILENT_USAGE_FETCH_JS, null)
                    saveCurrentCookies()

                    mainHandler.postDelayed({
                        if (!isFinishing && ::webView.isInitialized) {
                            webView.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null)
                            webView.evaluateJavascript(AutoApproveJsEngine.SILENT_USAGE_FETCH_JS, null)
                        }
                    }, 1500L)

                    pendingBroadcastMessage?.let { msg ->
                        pendingBroadcastMessage = null
                        mainHandler.postDelayed({ executeBroadcastSend(msg) }, 1400L)
                    }
                    pendingTalkMessage?.let { (rId, qId, msg) ->
                        pendingTalkMessage = null
                        mainHandler.postDelayed({ executeMiuseTalkPrompt(rId, qId, msg) }, 1800L)
                    }
                    if (pendingSyncUsage) {
                        pendingSyncUsage = false
                        mainHandler.postDelayed({ executeActiveUsageSync() }, 1200L)
                    }
                    pendingAgentGoal?.let { g ->
                        pendingAgentGoal = null
                        mainHandler.postDelayed({ startBrowserAgent(g) }, 1800L)
                    }
                    if (autoReturnToTalk && pendingTalkMessage == null && pendingBroadcastMessage == null) {
                        returnToMiuseTalkIfRequested()
                    }
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message?): Boolean {
                    val href = view?.hitTestResult?.extra
                    if (!href.isNullOrBlank() && isExternalBrowserTarget(href)) {
                        openInAppBrowser(href, preferSplit = true)
                        return false
                    }
                    val temp = WebView(this@BaseAccountActivity).apply {
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                val target = req?.url?.toString().orEmpty()
                                if (target.isNotBlank()) {
                                    if (isExternalBrowserTarget(target)) openInAppBrowser(target, preferSplit = true)
                                    else webView.loadUrl(target)
                                }
                                v?.destroy()
                                return true
                            }
                        }
                    }
                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                    transport?.webView = temp
                    resultMsg?.sendToTarget()
                    return true
                }

                override fun onShowFileChooser(wv: WebView?, filePathCb: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = filePathCb
                    val i = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    fileChooserLauncher.launch(Intent.createChooser(i, "Pilih File"))
                    return true
                }

                override fun onPermissionRequest(request: PermissionRequest?) {
                    request?.grant(request.resources)
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                handleWebDownload(url, userAgent, contentDisposition, mimeType)
            }
        }
        museContainer.addView(webView)
        safeAreaCol.addView(museContainer)
        rootFrame.addView(safeAreaCol)

        // ==================== 3. LOADING OVERLAY ====================
        loadingOverlay = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            addView(AuroraBackgroundView(this@BaseAccountActivity))

            val col = LinearLayout(this@BaseAccountActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            val badgeBox = FrameLayout(this@BaseAccountActivity).apply {
                layoutParams = LinearLayout.LayoutParams((74 * d).toInt(), (74 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL }
                addView(ProgressBar(this@BaseAccountActivity).apply {
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                })
                addView(TextView(this@BaseAccountActivity).apply {
                    text = "m"
                    textSize = 24f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                    setTextColor(c.accent)
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                })
            }
            col.addView(badgeBox)

            col.addView(TextView(this@BaseAccountActivity).apply {
                text = "Menyiapkan sesi & token..."
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textPrimary)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = (18 * d).toInt()
                }
            })
            col.addView(TextView(this@BaseAccountActivity).apply {
                text = slotName
                textSize = 13f
                setTextColor(c.textSecondary)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = (4 * d).toInt()
                    bottomMargin = (22 * d).toInt()
                }
            })
            col.addView(TextView(this@BaseAccountActivity).apply {
                text = "Lewati"
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 24f, d)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                }
                setPadding((28 * d).toInt(), (10 * d).toInt(), (28 * d).toInt(), (10 * d).toInt())
                setOnClickListener { loadingOverlay.visibility = View.GONE }
            })
            addView(col)
        }
        rootFrame.addView(loadingOverlay)
        mainHandler.postDelayed({ loadingOverlay.visibility = View.GONE }, 4200L)

        // ==================== 4. LIVE AUTO-APPROVE HUD & LOW-TOKEN BANNER ====================
        liveApproveHud = TextView(this).apply {
            text = ""
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.parseColor("#E60D9488"), Color.parseColor("#66FFFFFF"), 20f, d)
            setPadding((16 * d).toInt(), (9 * d).toInt(), (16 * d).toInt(), (9 * d).toInt())
            elevation = 12 * d
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                topMargin = (44 * d).toInt()
            }
        }
        rootFrame.addView(liveApproveHud)

        lowTokenBanner = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.pillDrawable(Color.parseColor("#F0B91C1C"), Color.parseColor("#66FFFFFF"), 18f, d)
            setPadding((14 * d).toInt(), (8 * d).toInt(), (10 * d).toInt(), (8 * d).toInt())
            elevation = 11 * d
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.TOP
                setMargins((14 * d).toInt(), (42 * d).toInt(), (14 * d).toInt(), 0)
            }
        }
        lowTokenBannerText = TextView(this).apply {
            text = "Token tipis!"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        lowTokenBanner.addView(lowTokenBannerText)
        lowTokenBanner.addView(TextView(this).apply {
            text = "Pindah Akun"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#B91C1C"))
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.WHITE, Color.TRANSPARENT, 12f, d)
            setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
            setOnClickListener { smartSwitchToHealthiestSlot() }
        })
        lowTokenBanner.addView(TextView(this).apply {
            text = "✕"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding((8 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt())
            setOnClickListener {
                lowTokenDismissed = true
                lowTokenBanner.visibility = View.GONE
            }
        })
        rootFrame.addView(lowTokenBanner)

        // ==================== 5. FLOATING 'm' HANDLE + LIVE TOKEN PILL ====================
        val handleW = (48 * d).toInt()
        floatingHandle = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.parseColor("#ECEDE7FF"), Color.parseColor("#996C4CE6"), 16f, d)
            setPadding((4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt(), (6 * d).toInt())
            elevation = 9 * d
            layoutParams = FrameLayout.LayoutParams(handleW, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
                marginEnd = (6 * d).toInt()
            }

            val topMini = FrameLayout(this@BaseAccountActivity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            topMini.addView(TextView(this@BaseAccountActivity).apply {
                text = "m"
                textSize = 18f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
                setTextColor(Color.parseColor("#1E1542"))
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            })
            handleAutoDot = View(this@BaseAccountActivity).apply {
                background = ThemeEngine.pillDrawable(Color.parseColor("#10B981"), Color.WHITE, 4f, d)
                layoutParams = FrameLayout.LayoutParams((8 * d).toInt(), (8 * d).toInt()).apply {
                    gravity = Gravity.END or Gravity.TOP
                    marginEnd = (3 * d).toInt()
                }
            }
            topMini.addView(handleAutoDot)
            addView(topMini)

            handleTokenBadge = TextView(this@BaseAccountActivity).apply {
                text = "—"
                textSize = 9.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(Color.parseColor("#6C4CE6"), Color.TRANSPARENT, 8f, d)
                setPadding((4 * d).toInt(), (1 * d).toInt(), (4 * d).toInt(), (1 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (3 * d).toInt()
                }
            }
            addView(handleTokenBadge)

            var downY = 0f
            var startY = 0f
            var moved = false
            setOnTouchListener { v, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> { downY = ev.rawY; startY = v.translationY; moved = false; true }
                    MotionEvent.ACTION_MOVE -> {
                        val dy = ev.rawY - downY
                        if (kotlin.math.abs(dy) > 10) moved = true
                        v.translationY = startY + dy
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) {
                            UiKit.haptic(v)
                            toggleQuickOverlay()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        rootFrame.addView(floatingHandle)
        refreshFloatingHandleBadge()
        refreshNativeChatHeader()
        setContentView(rootFrame)
    }

    // ==================== QUICK OVERLAY (ANIMATED SPRING POP-IN) ====================
    private fun toggleQuickOverlay() {
        quickModalOverlay?.let { overlay ->
            overlay.animate().alpha(0f).setDuration(150L).withEndAction {
                rootFrame.removeView(overlay)
            }.start()
            quickModalOverlay = null
            return
        }

        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val curSlot = AppStore.getSlot(this, activeSlotId)
        val allSlots = AppStore.syncLiveWarmStates(this)
        val settings = AppStore.getSettings(this)

        val backdrop = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#44000000"))
            alpha = 0f
            setOnClickListener { toggleQuickOverlay() }
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 26f, d).apply {
                setColor(if (c.isDark) Color.parseColor("#F5191533") else Color.parseColor("#F5F4EEFF"))
            }
            setPadding((18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt())
            elevation = 16 * d
            isClickable = true
            layoutParams = FrameLayout.LayoutParams((330 * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
            }
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(TextView(this).apply {
            text = "m"
            textSize = 18f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
            setTextColor(c.accent)
            setPadding(0, 0, (12 * d).toInt(), 0)
        })
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        titleCol.addView(TextView(this).apply { text = curSlot?.name ?: "Akun $activeSlotId"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        titleCol.addView(TextView(this).apply {
            val left = if ((curSlot?.weeklyTokenPercent ?: -1) >= 0) "${curSlot?.weeklyTokenPercent}% tersisa" else (curSlot?.weeklyTokenLeft ?: "—")
            val lim = curSlot?.weeklyTokenLimit ?: "100% Mingguan"
            text = "Sisa: $left · Batas: $lim"
            textSize = 11.5f
            setTextColor(c.textSecondary)
        })
        if (!curSlot?.weeklyResetText.isNullOrBlank() && curSlot?.weeklyResetText != "—") {
            titleCol.addView(TextView(this).apply { text = "Reset: ${curSlot?.weeklyResetText}"; textSize = 11f; setTextColor(c.accent) })
        }
        header.addView(titleCol)
        header.addView(MiuseIconView(this, MiuseIcon.CLOSE_X, c.textPrimary, strokeDp = 2.0f).apply {
            layoutParams = LinearLayout.LayoutParams((22 * d).toInt(), (22 * d).toInt())
            isClickable = true
            setOnClickListener { toggleQuickOverlay() }
        })
        card.addView(header)

        // Horizontal account switcher strip
        val hScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, (14 * d).toInt(), 0, (14 * d).toInt())
        }
        val strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        allSlots.forEach { s ->
            val isCurrent = s.slotId == activeSlotId
            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(
                    if (isCurrent) Color.parseColor("#2E6C4CE6") else c.cardBg,
                    if (isCurrent) c.accent else c.cardStroke,
                    16f, d
                )
                setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (8 * d).toInt() }
                setOnClickListener {
                    toggleQuickOverlay()
                    if (!isCurrent) SlotLauncher.openSlot(this@BaseAccountActivity, s.slotId)
                }
            }
            pill.addView(TextView(this).apply {
                text = s.name.take(1).uppercase()
                textSize = 16f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(c.accent, Color.TRANSPARENT, 22f, d)
                layoutParams = LinearLayout.LayoutParams((38 * d).toInt(), (38 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL }
            })
            pill.addView(TextView(this).apply {
                text = s.name
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textPrimary)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = (6 * d).toInt()
                }
            })
            pill.addView(TextView(this).apply {
                text = if (s.weeklyTokenPercent >= 0) "${s.weeklyTokenPercent}%" else s.weeklyTokenLeft
                textSize = 11f
                setTextColor(c.textSecondary)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL }
            })
            strip.addView(pill)
        }
        hScroll.addView(strip)
        card.addView(hScroll)

        card.addView(TextView(this).apply {
            text = "AKSI & KONTROL BROWSER"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f
            setTextColor(c.textSecondary)
            setPadding(0, (2 * d).toInt(), 0, (10 * d).toInt())
        })

        val isAutoOn = settings.autoApproveMaster && (curSlot?.autoApproveEnabled ?: true)
        val grid = GridLayout(this).apply {
            columnCount = 3
            rowCount = 3
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        fun addAction(icon: MiuseIcon, label: String, highlight: Boolean = false, onClick: () -> Unit) {
            val fg = if (highlight) Color.parseColor("#0D9488") else c.textPrimary
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding((5 * d).toInt(), (9 * d).toInt(), (5 * d).toInt(), (9 * d).toInt())
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    toggleQuickOverlay()
                    onClick()
                }
            }
            item.addView(MiuseIconView(this, icon, fg, strokeDp = 1.85f).apply {
                layoutParams = LinearLayout.LayoutParams((21 * d).toInt(), (21 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL }
            })
            item.addView(TextView(this).apply {
                text = label
                textSize = 11.5f
                gravity = Gravity.CENTER
                setTypeface(null, if (highlight) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(fg)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    topMargin = (5 * d).toInt()
                }
            })
            grid.addView(item)
        }

        addAction(MiuseIcon.PLAY, if (isBrowserAgentActive) "Stop\nAgent" else "Kontrol\nMuse", highlight = isBrowserAgentActive) {
            if (isBrowserAgentActive) stopBrowserAgent(silent = false) else showStartAgentDialog()
        }
        addAction(MiuseIcon.GLOBE, if (currentViewMode == VIEW_MODE_MUSE) "Browser\nIn-App" else "Tutup\nBrowser", highlight = currentViewMode != VIEW_MODE_MUSE) {
            if (currentViewMode == VIEW_MODE_MUSE) openInAppBrowser("", preferSplit = true) else {
                stopBrowserAgent(silent = true)
                setViewMode(VIEW_MODE_MUSE)
            }
        }
        val aaCnt = curSlot?.autoApproveCount ?: 0
        addAction(MiuseIcon.SHIELD_CHECK, if (isAutoOn) "Auto Approve\nAKTIF (${aaCnt}x)" else "Auto Approve\nMATI", highlight = isAutoOn) {
            startActivity(Intent(this, AutoApproveSettingsActivity::class.java))
        }
        addAction(MiuseIcon.REFRESH, "Muat\nUlang") { webView.reload() }
        addAction(MiuseIcon.PULSE, "Sync\nToken") {
            executeActiveUsageSync()
            Toast.makeText(this, "Menyinkronkan statistik token...", Toast.LENGTH_SHORT).show()
        }
        addAction(MiuseIcon.HOME, "Beranda") {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        addAction(MiuseIcon.ARROW_UP, "Broadcast") {
            startActivity(Intent(this, BroadcastActivity::class.java))
        }
        addAction(MiuseIcon.CHAT, "Miuse Talk") {
            startActivity(Intent(this, MiuseTalkActivity::class.java))
        }
        addAction(MiuseIcon.EYE, "Monitor") {
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("open_tab", 1)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
        card.addView(grid)

        fun footPill(lbl: String, onClick: () -> Unit) = TextView(this).apply {
            text = lbl
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
            setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                UiKit.haptic(this)
                toggleQuickOverlay()
                onClick()
            }
        }

        val quickFoot = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, (10 * d).toInt(), 0, 0) }
        quickFoot.addView(footPill("★ Prompt") {
            val prompts = AppStore.getPromptTemplates(this)
            if (prompts.isEmpty()) Toast.makeText(this, "Pustaka Prompt kosong.", Toast.LENGTH_SHORT).show()
            else {
                AlertDialog.Builder(this)
                    .setTitle("Kirim Prompt ke Chat Muse")
                    .setItems(prompts.map { "${it.title} (${it.category})" }.toTypedArray()) { _, which ->
                        executeBroadcastSend(prompts[which].body)
                        Toast.makeText(this, "Prompt dikirim!", Toast.LENGTH_SHORT).show()
                    }
                    .show()
            }
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = (6 * d).toInt() })
        quickFoot.addView(footPill("Catatan") { showQuickScratchpadDialog() }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = (6 * d).toInt() })
        quickFoot.addView(footPill("Cache") { executeClearCacheKeepCookies() })
        card.addView(quickFoot)

        val quickFoot2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, (7 * d).toInt(), 0, 0) }
        val curKeepOn = AppStore.getSettings(this).keepScreenOnActive
        quickFoot2.addView(footPill(if (curKeepOn) "Layar Nyala: ON" else "Layar Nyala: OFF") {
            val st = AppStore.getSettings(this)
            val next = !st.keepScreenOnActive
            AppStore.saveSettings(this, st.copy(keepScreenOnActive = next))
            if (next) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            Toast.makeText(this, if (next) "Layar tetap nyala: AKTIF" else "Layar tetap nyala: MATI", Toast.LENGTH_SHORT).show()
        }.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = (6 * d).toInt() })
        quickFoot2.addView(footPill("Akun Terbanyak") { smartSwitchToHealthiestSlot() })
        card.addView(quickFoot2)

        backdrop.addView(card)
        rootFrame.addView(backdrop)
        quickModalOverlay = backdrop
        backdrop.animate().alpha(1f).setDuration(180L).start()
        MotionKit.popIn(card)
    }

    // ==================== BROWSER MULTI-TAB, BOOKMARKS & AGENT ====================
    private fun resolveSlotUserAgent(mobileFallback: String): String {
        val slot = AppStore.getSlot(this, activeSlotId)
        val base = mobileFallback.ifBlank { WebSettings.getDefaultUserAgent(this).replace("; wv", "") }
        return when (slot?.userAgentProfile) {
            "mobile_ios" -> IOS_UA
            "desktop_chrome" -> DESKTOP_UA
            "custom" -> slot.customUserAgent.ifBlank { base }
            else -> base
        }
    }

    private fun applySlotUserAgent() {
        runOnUiThread {
            val ua = resolveSlotUserAgent(defaultMobileUa)
            if (::webView.isInitialized) {
                webView.settings.userAgentString = ua
                webView.reload()
            }
            val desk = AppStore.getSettings(this).inAppBrowserDesktopMode
            browserTabs.forEach { tab ->
                tab.settings.userAgentString = if (desk) DESKTOP_UA else ua
            }
            Toast.makeText(this, "User-Agent slot diperbarui!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyBrowserUserAgent(desktop: Boolean) {
        val ua = if (desktop) DESKTOP_UA else resolveSlotUserAgent(defaultMobileUa)
        browserTabs.forEach { it.settings.userAgentString = ua }
    }

    private fun executeSilentWarmupPing() {
        runOnUiThread {
            if (!::webView.isInitialized) return@runOnUiThread
            acquireShortWakeLock(20_000L)
            webView.onResume()
            webView.resumeTimers()
            AppStore.recordSlotHeartbeat(this, activeSlotId)
            webView.evaluateJavascript(
                "(function(){try{fetch(location.origin,{credentials:'include',cache:'no-store'}).catch(function(){});}catch(e){} if(window.__miuseBgPulse)window.__miuseBgPulse();})();",
                null
            )
            webView.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null)
        }
    }

    private fun executeClearCacheKeepCookies() {
        runOnUiThread {
            try {
                if (::webView.isInitialized) webView.clearCache(true)
                browserTabs.forEach { it.clearCache(true) }
                Toast.makeText(this, "Cache dibersihkan (cookie login tetap aman)!", Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {}
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createBrowserTabWebView(isDesk: Boolean): WebView {
        return WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                allowFileAccess = true
                allowContentAccess = true
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                if (defaultMobileUa.isBlank()) defaultMobileUa = userAgentString.replace("; wv", "")
                userAgentString = if (isDesk) DESKTOP_UA else resolveSlotUserAgent(defaultMobileUa)
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    browserHasLoadedOnce = true
                    browserProgress.visibility = View.GONE
                    if (view === browserWebView && !url.isNullOrBlank()) {
                        browserUrlEdit.setText(url)
                        AppStore.updateSlot(this@BaseAccountActivity, activeSlotId) {
                            it.copy(lastBrowserUrl = url, lastActiveTs = System.currentTimeMillis())
                        }
                    }
                    renderBrowserTabStrip()
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    if (view !== browserWebView) return
                    if (newProgress in 1..99) {
                        browserProgress.visibility = View.VISIBLE
                        browserProgress.progress = newProgress
                    } else {
                        browserProgress.visibility = View.GONE
                    }
                }

                override fun onShowFileChooser(wv: WebView?, filePathCb: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                    filePathCallback?.onReceiveValue(null)
                    filePathCallback = filePathCb
                    val i = Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    fileChooserLauncher.launch(Intent.createChooser(i, "Pilih File"))
                    return true
                }
            }
            setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                handleWebDownload(url, userAgent, contentDisposition, mimeType)
            }
        }
    }

    private fun renderBrowserTabStrip() {
        if (!::browserTabStrip.isInitialized) return
        val d = resources.displayMetrics.density
        browserTabStrip.removeAllViews()
        browserTabs.forEachIndexed { idx, wv ->
            val active = idx == activeBrowserTabIdx
            val rawTitle = wv.title?.takeIf { it.isNotBlank() }
                ?: try { Uri.parse(wv.url ?: "").host } catch (_: Throwable) { null }
                ?: "Tab ${idx + 1}"
            val shortTitle = rawTitle.take(14)

            val pill = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = ThemeEngine.pillDrawable(
                    if (active) Color.parseColor("#1E1542") else Color.WHITE,
                    Color.parseColor("#446C4CE6"),
                    11f, d
                )
                setPadding((9 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (5 * d).toInt() }
                setOnClickListener { switchBrowserTab(idx) }
            }
            pill.addView(TextView(this).apply {
                text = shortTitle
                textSize = 11f
                setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (active) Color.WHITE else Color.parseColor("#1D163A"))
            })
            if (browserTabs.size > 1) {
                pill.addView(TextView(this).apply {
                    text = " ×"
                    textSize = 12f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(if (active) Color.parseColor("#F87171") else Color.parseColor("#6E678A"))
                    setPadding((4 * d).toInt(), 0, (2 * d).toInt(), 0)
                    setOnClickListener { closeBrowserTab(idx) }
                })
            }
            browserTabStrip.addView(pill)
        }
        if (browserTabs.size < 5) {
            browserTabStrip.addView(TextView(this).apply {
                text = "+ Tab"
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#5B3DD6"))
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(Color.WHITE, Color.parseColor("#665B3DD6"), 11f, d)
                setPadding((9 * d).toInt(), (4 * d).toInt(), (9 * d).toInt(), (4 * d).toInt())
                setOnClickListener { addNewBrowserTab("https://www.google.com") }
            })
        }
    }

    private fun addNewBrowserTab(url: String) {
        if (browserTabs.size >= 5) {
            Toast.makeText(this, "Maksimal 5 tab browser per slot.", Toast.LENGTH_SHORT).show()
            return
        }
        val desk = AppStore.getSettings(this).inAppBrowserDesktopMode
        val newTab = createBrowserTabWebView(desk)
        browserTabs.add(newTab)
        browserTabHost.addView(newTab)
        switchBrowserTab(browserTabs.lastIndex)
        if (url.isNotBlank()) loadBrowserInput(url)
    }

    private fun switchBrowserTab(index: Int) {
        if (index !in browserTabs.indices) return
        activeBrowserTabIdx = index
        browserTabs.forEachIndexed { idx, wv ->
            wv.visibility = if (idx == index) View.VISIBLE else View.GONE
        }
        browserWebView = browserTabs[index]
        browserUrlEdit.setText(browserWebView.url ?: "")
        renderBrowserTabStrip()
    }

    private fun closeBrowserTab(index: Int) {
        if (browserTabs.size <= 1 || index !in browserTabs.indices) return
        val removed = browserTabs.removeAt(index)
        browserTabHost.removeView(removed)
        try { removed.destroy() } catch (_: Throwable) {}
        switchBrowserTab(index.coerceAtMost(browserTabs.lastIndex))
    }

    private fun renderBrowserBookmarks() {
        if (!::bookmarkRow.isInitialized) return
        val d = resources.displayMetrics.density
        bookmarkRow.removeAllViews()
        AppStore.getBrowserBookmarks(this).forEach { bm ->
            bookmarkRow.addView(TextView(this).apply {
                text = bm.title
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#5B3DD6"))
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(Color.WHITE, Color.parseColor("#336C4CE6"), 12f, d)
                setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener { loadBrowserInput(bm.url) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@BaseAccountActivity)
                        .setTitle("Hapus Bookmark '${bm.title}'?")
                        .setPositiveButton("Hapus") { _, _ ->
                            AppStore.deleteBrowserBookmark(this@BaseAccountActivity, bm.id)
                            renderBrowserBookmarks()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                    true
                }
            })
        }
    }

    private fun saveCurrentPageAsBookmark() {
        val curUrl = (if (::browserWebView.isInitialized) browserWebView.url else null)
            ?: browserUrlEdit.text.toString().trim()
        if (curUrl.isBlank()) {
            Toast.makeText(this, "Belum ada URL terbuka.", Toast.LENGTH_SHORT).show()
            return
        }
        val defaultTitle = (if (::browserWebView.isInitialized) browserWebView.title else null)
            ?.take(20)?.ifBlank { null }
            ?: try { Uri.parse(curUrl).host ?: "Situs" } catch (_: Throwable) { "Situs" }
        val et = EditText(this).apply { hint = "Nama bookmark"; setText(defaultTitle) }
        AlertDialog.Builder(this)
            .setTitle("Simpan Bookmark")
            .setMessage(curUrl)
            .setView(et)
            .setPositiveButton("Simpan") { _, _ ->
                AppStore.addBrowserBookmark(this, et.text.toString().trim().ifBlank { defaultTitle }, curUrl)
                renderBrowserBookmarks()
                Toast.makeText(this, "Bookmark disimpan! (tekan lama untuk hapus)", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun isExternalBrowserTarget(url: String): Boolean {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return false
        val host = try { Uri.parse(url).host?.lowercase().orEmpty() } catch (_: Throwable) { "" }
        if (host.isBlank()) return false
        if ("muse.ai" in host || "meta.com" in host || "meta.ai" in host) return false
        if ("facebook.com" in host || "fb.com" in host || "instagram.com" in host) return false
        if ("accounts.google.com" in host || "appleid.apple.com" in host) return false
        return true
    }

    private fun loadBrowserInput(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val target = when {
            trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            '.' in trimmed && ' ' !in trimmed -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${URLEncoder.encode(trimmed, "UTF-8")}"
        }
        browserUrlEdit.setText(target)
        browserWebView.loadUrl(target)
    }

    private fun openInAppBrowser(rawUrl: String = "", preferSplit: Boolean = true) {
        val target = rawUrl.ifBlank {
            AppStore.getSlot(this, activeSlotId)?.lastBrowserUrl?.ifBlank { "https://pr.social" } ?: "https://pr.social"
        }
        setViewMode(if (preferSplit) VIEW_MODE_SPLIT else VIEW_MODE_BROWSER)
        if (rawUrl.isNotBlank() || !browserHasLoadedOnce) {
            loadBrowserInput(target)
        }
    }

    private fun setViewMode(mode: Int) {
        currentViewMode = mode
        try {
            TransitionManager.beginDelayedTransition(safeAreaCol, AutoTransition().apply { duration = 200L })
        } catch (_: Throwable) {}
        when (mode) {
            VIEW_MODE_MUSE -> {
                browserPanel.visibility = View.GONE
                splitDivider.visibility = View.GONE
                museContainer.visibility = View.VISIBLE
                (museContainer.layoutParams as LinearLayout.LayoutParams).weight = 1f
            }
            VIEW_MODE_BROWSER -> {
                browserPanel.visibility = View.VISIBLE
                splitDivider.visibility = View.GONE
                museContainer.visibility = View.GONE
                (browserPanel.layoutParams as LinearLayout.LayoutParams).weight = 1f
                splitToggleChip.text = "Split"
            }
            VIEW_MODE_SPLIT -> {
                browserPanel.visibility = View.VISIBLE
                splitDivider.visibility = View.VISIBLE
                museContainer.visibility = View.VISIBLE
                (browserPanel.layoutParams as LinearLayout.LayoutParams).weight = 1.05f
                (museContainer.layoutParams as LinearLayout.LayoutParams).weight = 0.95f
                splitToggleChip.text = "Full"
            }
        }
        safeAreaCol.requestLayout()
    }

    private fun sendBrowserPageContextToMuse() {
        if (!::browserWebView.isInitialized) return
        browserWebView.evaluateJavascript(AutoApproveJsEngine.EXTRACT_BROWSER_PAGE_JS) { rawJson ->
            try {
                val unescaped = JSONObject("{\"v\":$rawJson}").optString("v", "{}")
                val o = JSONObject(unescaped)
                val url = o.optString("url", browserUrlEdit.text.toString())
                val title = o.optString("title", "")
                val body = o.optString("text", "")
                val msg = "[Browser In-App Aktif]\nURL: $url\nJudul: $title\nIsi Halaman:\n$body\n\nBantu baca halaman browser in-app di atas dan arahkan langkah berikutnya."
                if (currentViewMode == VIEW_MODE_BROWSER) setViewMode(VIEW_MODE_SPLIT)
                webView.evaluateJavascript(AutoApproveJsEngine.buildBroadcastSendScript(msg), null)
                AppStore.recordPromptActivity(this, activeSlotId)
                Toast.makeText(this, "Halaman browser dikirim ke Muse!", Toast.LENGTH_SHORT).show()
            } catch (_: Throwable) {
                Toast.makeText(this, "Gagal membaca halaman browser.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showStartAgentDialog() {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (4 * d).toInt())
        }
        val goalEt = EditText(this).apply {
            hint = "Mis. Cek tugas baru di pr.social lalu klik ambil..."
            setText(agentGoal)
        }
        box.addView(goalEt)

        val presetScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setPadding(0, (10 * d).toInt(), 0, (4 * d).toInt())
        }
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "★ Pustaka Prompt",
            "Cek tugas baru & klik ambil",
            "Baca halaman & arahkan langkah berikutnya",
            "Scroll & cari tombol klaim"
        ).forEach { preset ->
            presetRow.addView(TextView(this).apply {
                text = preset
                textSize = 11.5f
                setTextColor(Color.parseColor("#5B3DD6"))
                background = ThemeEngine.pillDrawable(Color.parseColor("#EFEAFC"), Color.parseColor("#556C4CE6"), 12f, d)
                setPadding((10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    if (preset == "★ Pustaka Prompt") {
                        val prompts = AppStore.getPromptTemplates(this@BaseAccountActivity)
                        if (prompts.isNotEmpty()) {
                            AlertDialog.Builder(this@BaseAccountActivity)
                                .setTitle("Pilih dari Pustaka Prompt")
                                .setItems(prompts.map { it.title }.toTypedArray()) { _, which ->
                                    goalEt.setText(prompts[which].body)
                                }
                                .show()
                        }
                    } else {
                        goalEt.setText(preset)
                    }
                }
            })
        }
        presetScroll.addView(presetRow)
        box.addView(presetScroll)

        AlertDialog.Builder(this)
            .setTitle("Kontrol Browser Otomatis (Muse Agent)")
            .setMessage("Muse akan membaca elemen bernomor (#1, #2, ...) di Browser In-App lalu otomatis klik, ketik, dan scroll sesuai perintahnya.")
            .setView(box)
            .setPositiveButton("Mulai Kontrol") { _, _ ->
                val goal = goalEt.text.toString().trim().ifBlank { "Baca halaman browser saat ini dan lakukan aksi yang paling tepat." }
                startBrowserAgent(goal)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun startBrowserAgent(goal: String) {
        val st = AppStore.getSettings(this)
        if (!st.inAppBrowserAgentEnabled) AppStore.saveSettings(this, st.copy(inAppBrowserAgentEnabled = true))
        openInAppBrowser("", preferSplit = true)

        isBrowserAgentActive = true
        agentGoal = goal
        agentStepCount = 0
        agentMaxSteps = st.inAppBrowserAgentMaxSteps.coerceIn(3, 50)
        agentSeqId++
        updateAgentUi("Memindai elemen Browser In-App...")

        val startDelay = if (browserHasLoadedOnce) 400L else 2200L
        mainHandler.postDelayed({
            if (isBrowserAgentActive) indexBrowserAndSendToMuse(lastActionReport = null)
        }, startDelay)
    }

    private fun stopBrowserAgent(silent: Boolean, reason: String = "Kontrol Muse dihentikan.") {
        isBrowserAgentActive = false
        agentSeqId++
        if (::webView.isInitialized) webView.evaluateJavascript(AutoApproveJsEngine.STOP_AGENT_WATCHER_JS, null)
        if (::browserWebView.isInitialized) browserWebView.evaluateJavascript(AutoApproveJsEngine.CLEAR_BROWSER_BADGES_JS, null)
        runOnUiThread {
            val d = resources.displayMetrics.density
            if (::agentToggleChip.isInitialized) {
                agentToggleChip.text = "▶ Kontrol Muse"
                agentToggleChip.background = ThemeEngine.pillDrawable(Color.parseColor("#0D9488"), Color.TRANSPARENT, 12f, d)
            }
            if (::agentStatusBar.isInitialized) agentStatusBar.visibility = View.GONE
            if (!silent) Toast.makeText(this, reason, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateAgentUi(status: String) {
        runOnUiThread {
            val d = resources.displayMetrics.density
            if (isBrowserAgentActive) {
                agentToggleChip.text = "■ Stop Agent"
                agentToggleChip.background = ThemeEngine.pillDrawable(Color.parseColor("#DC2626"), Color.TRANSPARENT, 12f, d)
                agentStatusBar.visibility = View.VISIBLE
                agentStatusText.text = "Agent ($agentStepCount/$agentMaxSteps): $status"
            } else {
                agentToggleChip.text = "▶ Kontrol Muse"
                agentToggleChip.background = ThemeEngine.pillDrawable(Color.parseColor("#0D9488"), Color.TRANSPARENT, 12f, d)
                agentStatusBar.visibility = View.GONE
            }
        }
    }

    private fun indexBrowserAndSendToMuse(lastActionReport: String?) {
        if (!isBrowserAgentActive || !::browserWebView.isInitialized || !::webView.isInitialized) return
        val showBadges = AppStore.getSettings(this).inAppBrowserShowBadges
        val currentSeq = agentSeqId

        browserWebView.evaluateJavascript(AutoApproveJsEngine.buildIndexBrowserDomScript(showBadges)) { rawJson ->
            if (!isBrowserAgentActive || currentSeq != agentSeqId) return@evaluateJavascript
            try {
                val unescaped = JSONObject("{\"v\":$rawJson}").optString("v", "{}")
                val o = JSONObject(unescaped)
                val url = o.optString("url", browserUrlEdit.text.toString())
                val title = o.optString("title", "")
                val scrollPct = o.optInt("scrollPct", 0)
                val bodyText = o.optString("text", "")
                val elsArr = o.optJSONArray("elements")

                val elLines = StringBuilder()
                if (elsArr != null) {
                    for (i in 0 until elsArr.length()) {
                        val e = elsArr.optJSONObject(i) ?: continue
                        val id = e.optInt("id")
                        val tag = e.optString("tag")
                        val type = e.optString("type")
                        val label = e.optString("label")
                        val curVal = e.optString("value")
                        val tagInfo = if (type.isNotBlank()) "$tag:$type" else tag
                        val valInfo = if (curVal.isNotBlank()) " (isi=\"$curVal\")" else ""
                        elLines.append("[$id] <$tagInfo> $label$valInfo\n")
                    }
                }

                val nextStep = agentStepCount + 1
                val prompt = buildString {
                    append("[MIUSE BROWSER AGENT - Langkah $nextStep/$agentMaxSteps]\n")
                    if (agentStepCount == 0) {
                        append("Kamu SEKARANG terhubung langsung ke Browser In-App melalui Miuse Agent. Jangan bilang browser tidak tersedia.\n")
                        append("Gunakan tag perintah ini di akhir jawabanmu agar Miuse langsung mengeksekusinya di browser:\n")
                        append("[OPEN: https://url] | [CLICK: id] | [TYPE: id | teks] | [TYPE_ENTER: id | teks] | [SCROLL: down/up] | [BACK] | [RELOAD] | [WAIT: detik] | [DONE: ringkasan]\n")
                        append("Tugas: $agentGoal\n")
                    } else {
                        append("Tugas: $agentGoal\n")
                        if (!lastActionReport.isNullOrBlank()) append("Hasil aksi sebelumnya:\n$lastActionReport\n")
                    }
                    append("URL: $url ($title) | Scroll: $scrollPct%\n")
                    append("Elemen interaktif terlihat:\n")
                    append(if (elLines.isNotEmpty()) elLines.toString() else "(tidak ada elemen interaktif terdeteksi)\n")
                    if (bodyText.isNotBlank()) append("Ringkasan teks layar:\n$bodyText\n")
                    append("Balas singkat lalu tulis 1-3 tag perintah [...] (atau [DONE: ...] jika sudah selesai / butuh login manual).")
                }

                updateAgentUi("Menunggu keputusan Muse...")
                webView.resumeTimers()
                AppStore.recordPromptActivity(this, activeSlotId)
                webView.evaluateJavascript(AutoApproveJsEngine.buildAgentSendAndWatchScript(prompt, currentSeq), null)
            } catch (e: Throwable) {
                stopBrowserAgent(silent = false, reason = "Gagal memindai browser: ${e.message}")
            }
        }
    }

    private fun parseAgentCommands(replyText: String): List<AgentCommand> {
        val regex = Regex("""\[(OPEN|CLICK|TYPE_ENTER|TYPE|SCROLL|BACK|RELOAD|WAIT|DONE)(?::\s*([^\]]*))?\]""", RegexOption.IGNORE_CASE)
        return regex.findAll(replyText).map { m ->
            AgentCommand(m.groupValues[1].uppercase(), m.groupValues[2].trim())
        }.toList()
    }

    private fun handleAgentCommands(seq: Int, replyText: String) {
        if (!isBrowserAgentActive || seq != agentSeqId) return
        val cmds = parseAgentCommands(replyText)
        if (cmds.isEmpty()) {
            stopBrowserAgent(silent = false, reason = "Muse selesai menjawab (tidak ada perintah lanjutan).")
            return
        }
        val doneCmd = cmds.firstOrNull { it.cmd == "DONE" }
        val executable = cmds.filterNot { it.cmd == "DONE" }.take(4)
        if (executable.isEmpty() && doneCmd != null) {
            stopBrowserAgent(silent = false, reason = "✓ Selesai: ${doneCmd.arg.ifBlank { "Tugas selesai!" }}")
            return
        }
        agentStepCount++
        if (agentStepCount > agentMaxSteps) {
            stopBrowserAgent(silent = false, reason = "Batas $agentMaxSteps langkah Agent tercapai.")
            return
        }
        val results = mutableListOf<String>()
        executeCommandChain(seq, executable, 0, results, doneAfter = doneCmd?.arg)
    }

    private fun executeCommandChain(seq: Int, commands: List<AgentCommand>, index: Int, results: MutableList<String>, doneAfter: String?) {
        if (!isBrowserAgentActive || seq != agentSeqId) return
        if (index >= commands.size) {
            if (doneAfter != null) stopBrowserAgent(silent = false, reason = "✓ Selesai: ${doneAfter.ifBlank { "Tugas selesai!" }}")
            else indexBrowserAndSendToMuse(lastActionReport = results.joinToString("\n"))
            return
        }
        val c = commands[index]
        when (c.cmd) {
            "OPEN" -> {
                updateAgentUi("Membuka ${c.arg}...")
                loadBrowserInput(c.arg)
                results.add("✓ OPEN ${c.arg}")
                mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, 2400L)
            }
            "BACK" -> {
                updateAgentUi("Kembali...")
                if (browserWebView.canGoBack()) browserWebView.goBack()
                results.add("✓ BACK")
                mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, 1800L)
            }
            "RELOAD" -> {
                updateAgentUi("Memuat ulang...")
                browserWebView.reload()
                results.add("✓ RELOAD")
                mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, 2000L)
            }
            "WAIT" -> {
                val secs = c.arg.toLongOrNull()?.coerceIn(1L, 10L) ?: 2L
                updateAgentUi("Menunggu ${secs}d...")
                results.add("✓ WAIT ${secs}s")
                mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, secs * 1000L)
            }
            "SCROLL" -> {
                val dir = c.arg.ifBlank { "down" }
                updateAgentUi("Scroll $dir...")
                browserWebView.evaluateJavascript(AutoApproveJsEngine.buildExecuteBrowserActionScript("SCROLL", dir, "")) { raw ->
                    results.add(parseActionResult(raw, "SCROLL $dir"))
                    mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, 900L)
                }
            }
            "CLICK" -> {
                updateAgentUi("Klik #${c.arg}...")
                browserWebView.evaluateJavascript(AutoApproveJsEngine.buildExecuteBrowserActionScript("CLICK", c.arg, "")) { raw ->
                    results.add(parseActionResult(raw, "CLICK ${c.arg}"))
                    mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, 1900L)
                }
            }
            "TYPE", "TYPE_ENTER" -> {
                val parts = c.arg.split("|", limit = 2)
                val targetId = parts.getOrNull(0)?.trim().orEmpty()
                val textVal = parts.getOrNull(1)?.trim().orEmpty()
                updateAgentUi("Mengetik di #$targetId...")
                browserWebView.evaluateJavascript(AutoApproveJsEngine.buildExecuteBrowserActionScript(c.cmd, targetId, textVal)) { raw ->
                    results.add(parseActionResult(raw, "${c.cmd} $targetId"))
                    val delayMs = if (c.cmd == "TYPE_ENTER") 1900L else 900L
                    mainHandler.postDelayed({ executeCommandChain(seq, commands, index + 1, results, doneAfter) }, delayMs)
                }
            }
            else -> executeCommandChain(seq, commands, index + 1, results, doneAfter)
        }
    }

    private fun parseActionResult(rawJson: String?, fallback: String): String {
        return try {
            val unescaped = JSONObject("{\"v\":$rawJson}").optString("v", "{}")
            val o = JSONObject(unescaped)
            (if (o.optBoolean("ok", false)) "✓ " else "✕ ") + o.optString("detail", fallback)
        } catch (_: Throwable) {
            "✓ $fallback"
        }
    }

    // ==================== LIVE TOKEN BADGE, HUD, SCRATCHPAD & AUTO-APPROVE ====================
    private fun applyIsolatedWebViewProfile(wv: WebView, slotId: Int) {
        if (slotId <= 12) return // Slots 1..12 already have dedicated OS process directories
        try {
            val featCls = Class.forName("androidx.webkit.WebViewFeature")
            val isSupported = featCls.getMethod("isFeatureSupported", String::class.java)
                .invoke(null, "MULTI_PROFILE") as? Boolean ?: false
            if (isSupported) {
                val compatCls = Class.forName("androidx.webkit.WebViewCompat")
                compatCls.getMethod("setProfile", WebView::class.java, String::class.java)
                    .invoke(null, wv, "miuse_acc_$slotId")
            }
        } catch (_: Throwable) {}

        // Also seed saved cookies for this slot into CookieManager if present
        try {
            val slot = AppStore.getSlot(this, slotId)
            val rawCookies = slot?.lastCookies.orEmpty()
            val targetUrl = slot?.url?.ifBlank { "https://muse.ai" } ?: "https://muse.ai"
            if (rawCookies.isNotBlank()) {
                val cm = CookieManager.getInstance()
                rawCookies.split(";").forEach { pair ->
                    val trimmed = pair.trim()
                    if (trimmed.contains("=")) cm.setCookie(targetUrl, trimmed)
                }
                cm.flush()
            }
        } catch (_: Throwable) {}
    }

    private fun refreshNativeChatHeader() {
        runOnUiThread {
            if (!::chatHeaderNameTv.isInitialized) return@runOnUiThread
            val d = resources.displayMetrics.density
            val s = AppStore.getSettings(this)
            val slot = AppStore.getSlot(this, activeSlotId) ?: return@runOnUiThread
            val mask = s.privacyMaskEnabled

            chatHeaderNameTv.text = AppStore.maskDisplayName(slot.name, mask)
            val emailPart = if (slot.email.isNotBlank()) AppStore.maskEmail(slot.email, mask) else (if (slot.planName != "—") slot.planName else "Slot #${slot.slotId}")
            val extraPart = if (slot.extraTokensLeft != "—" && slot.extraTokensLeft.isNotBlank()) " · Extra ${slot.extraTokensLeft}" else ""
            chatHeaderSubTv.text = emailPart + extraPart

            val usedPct = when {
                slot.weeklyTokenUsedPercent >= 0 -> slot.weeklyTokenUsedPercent
                slot.weeklyTokenPercent >= 0 -> 100 - slot.weeklyTokenPercent
                else -> -1
            }
            if (usedPct >= 0) {
                chatHeaderUsagePill.text = "Used $usedPct%"
                val pillColor = when {
                    usedPct >= 80 -> Color.parseColor("#DC2626")
                    usedPct >= 50 -> Color.parseColor("#D97706")
                    else -> Color.parseColor("#0D9488")
                }
                chatHeaderUsagePill.background = ThemeEngine.pillDrawable(pillColor, Color.TRANSPARENT, 10f, d)
            } else {
                chatHeaderUsagePill.text = "Cek Kuota"
            }

            if (slot.vmId.isNotBlank()) {
                chatHeaderVmChip.text = "VM: ${slot.vmId.take(10)}…"
                chatHeaderVmChip.visibility = View.VISIBLE
            } else {
                chatHeaderVmChip.visibility = View.GONE
            }

            chatHeaderMetaBtn.text = if (slot.accountTag == "meta" || slot.savedMetaTs > 0L) "Meta ✓" else "Save Meta"
        }
    }

    private fun refreshFloatingHandleBadge() {
        runOnUiThread {
            if (!::handleTokenBadge.isInitialized) return@runOnUiThread
            val d = resources.displayMetrics.density
            val s = AppStore.getSettings(this)
            val slot = AppStore.getSlot(this, activeSlotId)
            val autoOn = s.autoApproveMaster && (slot?.autoApproveEnabled ?: true)
            handleAutoDot.visibility = if (autoOn) View.VISIBLE else View.GONE

            if (!s.showTokenBadgeOnHandle) {
                handleTokenBadge.visibility = View.GONE
                return@runOnUiThread
            }
            handleTokenBadge.visibility = View.VISIBLE
            val pct = slot?.weeklyTokenPercent ?: -1
            if (pct >= 0) {
                handleTokenBadge.text = "$pct%"
                val col = when {
                    pct < 20 -> Color.parseColor("#DC2626")
                    pct < 50 -> Color.parseColor("#D97706")
                    else -> Color.parseColor("#0D9488")
                }
                handleTokenBadge.background = ThemeEngine.pillDrawable(col, Color.TRANSPARENT, 8f, d)
                checkLowTokenBanner(pct, s)
            } else {
                handleTokenBadge.text = if (slot?.isLoggedIn == true) "Sync" else "—"
                handleTokenBadge.background = ThemeEngine.pillDrawable(Color.parseColor("#6C4CE6"), Color.TRANSPARENT, 8f, d)
            }
        }
    }

    private fun checkLowTokenBanner(pct: Int, s: AppSettings) {
        if (lowTokenDismissed || !s.smartTokenRotationEnabled) return
        if (pct in 0 until s.tokenLowThresholdPercent.coerceIn(1, 50)) {
            val best = AppStore.pickBestAvailableSlot(this, 0)
            if (best != null && best.slotId != activeSlotId) {
                val bestPct = if (best.weeklyTokenPercent >= 0) " (${best.weeklyTokenPercent}%)" else ""
                lowTokenBannerText.text = "Sisa token tipis ($pct%) · Rekomendasi: ${best.name}$bestPct"
                lowTokenBanner.visibility = View.VISIBLE
            }
        } else {
            lowTokenBanner.visibility = View.GONE
        }
    }

    private fun smartSwitchToHealthiestSlot() {
        val slots = AppStore.syncLiveWarmStates(this).filter { it.slotId != activeSlotId }
        if (slots.isEmpty()) {
            Toast.makeText(this, "Belum ada akun lain untuk dipindah.", Toast.LENGTH_SHORT).show()
            return
        }
        val best = slots.sortedWith(
            compareByDescending<SlotAccount> { if (it.weeklyTokenPercent >= 0) it.weeklyTokenPercent else 50 }
                .thenByDescending { it.isWarm }
        ).first()
        val pctLabel = if (best.weeklyTokenPercent >= 0) " (${best.weeklyTokenPercent}%)" else ""
        Toast.makeText(this, "Pindah ke ${best.name}$pctLabel", Toast.LENGTH_SHORT).show()
        SlotLauncher.openSlot(this, best.slotId)
    }

    private fun showQuickScratchpadDialog() {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((18 * d).toInt(), (10 * d).toInt(), (18 * d).toInt(), (4 * d).toInt()) }
        val et = EditText(this).apply {
            hint = "Tulis catatan, link tugas, atau snippet lintas semua slot..."
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
            setText(AppStore.getQuickNote(this@BaseAccountActivity))
        }
        box.addView(et)
        AlertDialog.Builder(this)
            .setTitle("Catatan Cepat (Lintas Semua Slot)")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                AppStore.saveQuickNote(this, et.text.toString())
                Toast.makeText(this, "Catatan disimpan!", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Kirim ke Chat") { _, _ ->
                val txt = et.text.toString().trim()
                AppStore.saveQuickNote(this, txt)
                if (txt.isNotBlank()) {
                    executeBroadcastSend(txt)
                    Toast.makeText(this, "Catatan dikirim ke Muse!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showApproveHud(message: String, isWarning: Boolean = false) {
        runOnUiThread {
            if (!::liveApproveHud.isInitialized) return@runOnUiThread
            val d = resources.displayMetrics.density
            val bg = if (isWarning) Color.parseColor("#E6D97706") else Color.parseColor("#E60D9488")
            liveApproveHud.background = ThemeEngine.pillDrawable(bg, Color.parseColor("#66FFFFFF"), 20f, d)
            liveApproveHud.text = message
            liveApproveHud.alpha = 0f
            liveApproveHud.visibility = View.VISIBLE
            liveApproveHud.animate().alpha(1f).setDuration(180L).start()
            mainHandler.removeCallbacks(hideHudRunnable)
            mainHandler.postDelayed(hideHudRunnable, 2800L)
        }
    }

    private fun injectAutoApprove() {
        val s = AppStore.getSettings(this)
        val slot = AppStore.getSlot(this, activeSlotId)
        val enabled = s.autoApproveMaster && (slot?.autoApproveEnabled ?: true)
        val js = AutoApproveJsEngine.buildAutoApproveScript(
            enabled = enabled,
            fullBypass = s.autoApproveFullBypass,
            hardFence = s.hardFencePaymentOtp,
            visualHud = s.autoApproveVisualHud,
            customKeywordsCsv = s.autoApproveCustomKeywords
        )
        webView.evaluateJavascript(js, null)
        refreshFloatingHandleBadge()
        refreshNativeChatHeader()
    }

    private fun injectBrowserBridge() {
        val s = AppStore.getSettings(this)
        webView.evaluateJavascript(AutoApproveJsEngine.buildBrowserAndPromptBridgeScript(s.inAppBrowserAutoOpen), null)
    }

    private fun executeActiveUsageSync() {
        if (!::webView.isInitialized) return
        webView.resumeTimers()
        webView.evaluateJavascript(AutoApproveJsEngine.SILENT_USAGE_FETCH_JS, null)
        webView.evaluateJavascript(AutoApproveJsEngine.ACTIVE_SYNC_USAGE_JS, null)
        mainHandler.postDelayed({ if (::webView.isInitialized) webView.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null) }, 2500L)
        mainHandler.postDelayed({ if (::webView.isInitialized) webView.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null) }, 5500L)
    }

    // ==================== NATIVE MIUSE TALK WATCHER & LIFECYCLE ====================
    private fun acquireShortWakeLock(durationMs: Long = 180_000L) {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "miuse:slot$activeSlotId")
                wakeLock?.setReferenceCounted(false)
            }
            wakeLock?.acquire(durationMs)
        } catch (_: Throwable) {}
    }

    private fun returnToMiuseTalkIfRequested() {
        if (!autoReturnToTalk) return
        autoReturnToTalk = false
        mainHandler.postDelayed({
            try {
                startActivity(Intent(this, MiuseTalkActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                })
            } catch (_: Throwable) {
                moveTaskToBack(true)
            }
        }, 700L)
    }

    private fun stopTalkWatcher() {
        talkWatchActive = false
        talkWatchRunnable?.let { mainHandler.removeCallbacks(it) }
        talkWatchRunnable = null
    }

    override fun onPause() {
        super.onPause()
        if (!isFinishing && ::webView.isInitialized) {
            webView.onResume()
            webView.resumeTimers()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isFinishing && ::webView.isInitialized) {
            webView.onResume()
            webView.resumeTimers()
            webView.postInvalidate()
        }
    }

    private fun executeBroadcastSend(msg: String) {
        if (!::webView.isInitialized) return
        webView.resumeTimers()
        AppStore.recordPromptActivity(this, activeSlotId)
        AppStore.setBroadcastStatus(this, activeSlotId, "SENDING", "Mengetik pesan...")
        webView.evaluateJavascript(AutoApproveJsEngine.buildBroadcastSendScript(msg), null)
    }

    private fun executeMiuseTalkPrompt(roomId: String, reqId: String, msg: String, attempt: Int = 0) {
        if (!::webView.isInitialized) return
        if (attempt == 0) stopTalkWatcher()
        acquireShortWakeLock(210_000L)
        webView.onResume()
        webView.resumeTimers()
        webView.postInvalidate()
        webView.evaluateJavascript(AutoApproveJsEngine.ALWAYS_VISIBLE_JS, null)
        AppStore.recordSlotHeartbeat(this, activeSlotId)
        if (attempt == 0) AppStore.recordPromptActivity(this, activeSlotId)

        val slotName = AppStore.getSlot(this, activeSlotId)?.name ?: "Akun $activeSlotId"
        webView.evaluateJavascript(AutoApproveJsEngine.buildSendTalkMessageScript(msg)) { raw ->
            try {
                val unescaped = JSONObject("{\"v\":$raw}").optString("v", "{}")
                val o = JSONObject(unescaped)
                if (!o.optBoolean("ok", true)) {
                    if (attempt < 12) {
                        SlotLauncher.notifyTalkStatus(this@BaseAccountActivity, roomId, "Menyiapkan $slotName (${attempt + 1}/12)...")
                        mainHandler.postDelayed({ executeMiuseTalkPrompt(roomId, reqId, msg, attempt + 1) }, 1000L)
                        return@evaluateJavascript
                    }
                    val detail = o.optString("detail", "Kolom chat belum siap")
                    AppStore.addMiuseTalkMessage(
                        this@BaseAccountActivity,
                        MiuseTalkMessage(UUID.randomUUID().toString(), roomId, "Sistem Miuse", "$slotName: $detail")
                    )
                    SlotLauncher.notifyTalkUpdated(this@BaseAccountActivity, roomId)
                    returnToMiuseTalkIfRequested()
                    return@evaluateJavascript
                }
            } catch (_: Throwable) {}

            mainHandler.postDelayed({
                if (::webView.isInitialized) {
                    webView.onResume()
                    webView.resumeTimers()
                    webView.evaluateJavascript(AutoApproveJsEngine.CLICK_SEND_IF_PENDING_JS, null)
                }
            }, 420L)

            talkWatchActive = true
            talkWatchRoomId = roomId
            talkWatchReqId = reqId
            talkWatchTicks = 0
            talkWatchSawWorking = false
            talkWatchLastStreamed = ""
            talkWatchLastCand = ""
            talkWatchStableCount = 0

            val r = object : Runnable {
                override fun run() {
                    if (!talkWatchActive || !::webView.isInitialized) return
                    talkWatchTicks++
                    webView.onResume()
                    webView.resumeTimers()
                    webView.postInvalidate()
                    AppStore.recordSlotHeartbeat(this@BaseAccountActivity, activeSlotId)

                    webView.evaluateJavascript(AutoApproveJsEngine.POLL_TALK_STATE_JS) { pollRaw ->
                        if (!talkWatchActive) return@evaluateJavascript
                        var phase = ""
                        var cand = ""
                        try {
                            val unescaped = JSONObject("{\"v\":$pollRaw}").optString("v", "{}")
                            val o = JSONObject(unescaped)
                            phase = o.optString("phase", "").trim()
                            cand = o.optString("cand", "").trim()
                        } catch (_: Throwable) {}

                        if (phase.isNotBlank()) {
                            talkWatchSawWorking = true
                            talkWatchStableCount = 0
                            if (talkWatchTicks == 1 || talkWatchTicks % 3 == 0) {
                                SlotLauncher.notifyTalkStatus(this@BaseAccountActivity, talkWatchRoomId, "$slotName $phase")
                            }
                        }

                        if (cand.length >= 2 && cand != talkWatchLastStreamed) {
                            talkWatchLastStreamed = cand
                            emitTalkStream(talkWatchRoomId, talkWatchReqId, cand)
                        }

                        val stillWorking = phase.isNotBlank() && talkWatchTicks < 240
                        val readyToFinalize = !stillWorking && (talkWatchSawWorking || talkWatchTicks >= 3)

                        if (readyToFinalize && cand.length >= 2) {
                            if (cand == talkWatchLastCand) talkWatchStableCount++
                            else {
                                talkWatchLastCand = cand
                                talkWatchStableCount = 0
                            }
                            if (talkWatchStableCount >= 2 || talkWatchTicks >= 240) {
                                val finalRoom = talkWatchRoomId
                                val finalReq = talkWatchReqId
                                stopTalkWatcher()
                                webView.evaluateJavascript(AutoApproveJsEngine.MARK_ALL_BUBBLES_SEEN_JS, null)
                                emitTalkFinalReply(finalRoom, finalReq, cand)
                                return@evaluateJavascript
                            }
                        } else if (talkWatchTicks >= 240) {
                            val finalRoom = talkWatchRoomId
                            stopTalkWatcher()
                            AppStore.addMiuseTalkMessage(
                                this@BaseAccountActivity,
                                MiuseTalkMessage(UUID.randomUUID().toString(), finalRoom, "Sistem Miuse", "$slotName: Timeout 180d (server Muse terlalu lama merespons)")
                            )
                            SlotLauncher.notifyTalkUpdated(this@BaseAccountActivity, finalRoom)
                            return@evaluateJavascript
                        }

                        if (talkWatchActive) mainHandler.postDelayed(this, 750L)
                    }
                }
            }
            talkWatchRunnable = r
            mainHandler.postDelayed(r, 950L)
            returnToMiuseTalkIfRequested()
        }
    }

    private fun executePullLastReply(roomId: String) {
        if (!::webView.isInitialized) return
        webView.resumeTimers()
        webView.evaluateJavascript(AutoApproveJsEngine.buildPullLastReplyScript(roomId), null)
    }

    private fun emitTalkStream(roomId: String, reqId: String, partialText: String) {
        val clean = partialText.trim()
        if (clean.isEmpty()) return
        val slotName = AppStore.getSlot(this, activeSlotId)?.name ?: "Akun $activeSlotId"
        val msgId = "live_${activeSlotId}_$reqId"
        if (AppStore.hasRecentDuplicateMessage(this, roomId, slotName, clean, excludeId = msgId)) return
        AppStore.upsertMiuseTalkMessage(this, MiuseTalkMessage(id = msgId, roomId = roomId, sender = slotName, text = clean, isStreaming = true))
        SlotLauncher.notifyTalkUpdated(this, roomId)
    }

    private fun emitTalkFinalReply(roomId: String, reqId: String, replyText: String) {
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        val slotName = AppStore.getSlot(this, activeSlotId)?.name ?: "Akun $activeSlotId"
        val msgId = if (reqId.startsWith("manual_")) UUID.randomUUID().toString() else "live_${activeSlotId}_$reqId"
        if (AppStore.hasRecentDuplicateMessage(this, roomId, slotName, clean, excludeId = msgId)) return
        AppStore.upsertMiuseTalkMessage(this, MiuseTalkMessage(id = msgId, roomId = roomId, sender = slotName, text = clean, isStreaming = false))
        SlotLauncher.notifyTalkUpdated(this, roomId)

        if (!reqId.startsWith("manual_")) {
            val nextTurn = AppStore.claimNextRelayTurn(this, roomId, activeSlotId, clean)
            if (nextTurn != null) {
                val settings = AppStore.getSettings(this)
                val roster = AppStore.buildTeamRosterSummary(this, roomId)
                val recentCtx = if (settings.teamRelayShareContext) AppStore.buildRecentContextBlock(this, roomId, 5) else ""
                val roleGuide = buildString {
                    append("Peranmu: ${nextTurn.nextRole}.")
                    if (nextTurn.nextInstruction.isNotBlank()) append(" Fokus kerjamu: ${nextTurn.nextInstruction}")
                }
                val trimmedLatest = clean.take(1000)
                val relayPrompt = buildString {
                    append("[Diskusi Tim Miuse · Anggota: $roster]\n")
                    if (recentCtx.isNotBlank()) append("Riwayat diskusi terakhir:\n$recentCtx\n\n")
                    append("Pesan terbaru dari $slotName: \"$trimmedLatest\"\n")
                    append("Kamu adalah ${nextTurn.nextSlotName}. $roleGuide ")
                    append("Lanjutkan kerja sama tim secara singkat, konkret, tanpa mengulang poin sebelumnya, dan sebut @nama rekan jika ingin mengoper tugas spesifik.")
                }
                val roundLabel = if (nextTurn.maxRounds <= 0) "∞ #${nextTurn.roundNumber}" else "${nextTurn.roundNumber}/${nextTurn.maxRounds}"
                val wakeTag = if (nextTurn.isNextWarm) "" else " (auto-buka sesi)"
                SlotLauncher.notifyTalkStatus(this, roomId, "Saling Balas ($roundLabel): $slotName → ${nextTurn.nextSlotName}$wakeTag...")
                val nextReqId = "relay_${nextTurn.roundNumber}_${System.currentTimeMillis()}"
                mainHandler.postDelayed({
                    if (AppStore.isRelayActive(this, roomId) || nextTurn.maxRounds > 0) {
                        if (nextTurn.isNextWarm) {
                            SlotLauncher.sendTalkPromptToWarmSlot(this, nextTurn.nextSlotId, roomId, nextReqId, relayPrompt)
                        } else {
                            SlotLauncher.openSlot(this, nextTurn.nextSlotId, talkMessage = relayPrompt, talkRoomId = roomId, talkReqId = nextReqId, autoReturnToTalk = true)
                        }
                    }
                }, nextTurn.delayMs)
            }
        }
    }

    private fun saveCurrentCookies() {
        try {
            val url = webView.url ?: "https://muse.ai"
            val cookieStr = CookieManager.getInstance().getCookie(url) ?: ""
            if (cookieStr.isNotBlank()) {
                AppStore.updateSlot(this, activeSlotId) { it.copy(lastCookies = cookieStr, isWarm = true) }
            }
        } catch (_: Throwable) {}
    }

    private fun handleWebDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val slotName = AppStore.getSlot(this, activeSlotId)?.name ?: "Akun $activeSlotId"
        try {
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(url)).apply {
                setMimeType(mimeType)
                addRequestHeader("User-Agent", userAgent)
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                setTitle(fileName)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            dm.enqueue(req)
            AppStore.addDownloadLog(this, DownloadEntry(UUID.randomUUID().toString(), activeSlotId, slotName, fileName, url, "SUCCESS"))
            Toast.makeText(this, "Mengunduh: $fileName", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            AppStore.addDownloadLog(this, DownloadEntry(UUID.randomUUID().toString(), activeSlotId, slotName, fileName, url, "FAILED", e.message ?: "Error"))
            Toast.makeText(this, "Gagal unduh: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun notifyNewMessage(slotName: String, snippet: String) {
        if (!AppStore.getSettings(this).notifyAccountMessage) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val chId = "miuse_msg"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(chId, "Pesan Akun Miuse", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val n = NotificationCompat.Builder(this, chId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Pesan baru di $slotName")
            .setContentText(snippet.take(100))
            .setAutoCancel(true)
            .build()
        nm.notify(4000 + activeSlotId, n)
    }

    inner class JsBridge {
        @JavascriptInterface
        fun onOpenInAppBrowser(url: String) {
            if (url.isBlank()) return
            runOnUiThread {
                openInAppBrowser(url, preferSplit = true)
                Toast.makeText(this@BaseAccountActivity, "Browser In-App: $url", Toast.LENGTH_SHORT).show()
            }
        }

        @JavascriptInterface
        fun onAgentMuseReply(seq: Int, replyText: String) {
            runOnUiThread { handleAgentCommands(seq, replyText) }
        }

        @JavascriptInterface
        fun onAgentMuseError(err: String) {
            runOnUiThread { stopBrowserAgent(silent = false, reason = err) }
        }

        @JavascriptInterface
        fun onUserPromptSubmitted(snippet: String) {
            AppStore.recordPromptActivity(this@BaseAccountActivity, activeSlotId)
        }

        @JavascriptInterface
        fun onTokenDataLive(jsonStr: String) {
            try {
                val o = JSONObject(jsonStr)
                val leftPct = o.optInt("leftPercent", -1)
                val usedPct = o.optInt("usedPercent", -1)
                val label = o.optString("tokenLabel", "")
                val limit = o.optString("tokenLimit", "")
                val extra = o.optString("extraTokens", "")
                val plan = o.optString("planName", "")
                val reset = o.optString("resetText", "")
                val vmId = o.optString("vmId", "").trim()
                val emailLive = o.optString("email", "").trim()
                if (leftPct < 0 && usedPct < 0 && label.isBlank() && plan.isBlank() && reset.isBlank() && vmId.isBlank() && emailLive.isBlank()) return

                AppStore.updateSlot(this@BaseAccountActivity, activeSlotId) {
                    it.copy(
                        isLoggedIn = true,
                        isWarm = true,
                        weeklyTokenPercent = if (leftPct >= 0) leftPct else it.weeklyTokenPercent,
                        weeklyTokenUsedPercent = if (usedPct >= 0) usedPct else it.weeklyTokenUsedPercent,
                        weeklyTokenLeft = if (label.isNotBlank()) label else it.weeklyTokenLeft,
                        weeklyTokenLimit = if (limit.isNotBlank()) limit else it.weeklyTokenLimit,
                        extraTokensLeft = if (extra.isNotBlank()) extra else it.extraTokensLeft,
                        planName = if (plan.isNotBlank()) plan else it.planName,
                        weeklyResetText = if (reset.isNotBlank()) reset else it.weeklyResetText,
                        vmId = if (vmId.isNotBlank()) vmId else it.vmId,
                        email = if (emailLive.isNotBlank() && it.email.isBlank()) emailLive else it.email,
                        tokenSyncTs = System.currentTimeMillis()
                    )
                }
                SlotLauncher.notifySlotUpdated(this@BaseAccountActivity, activeSlotId)
                refreshFloatingHandleBadge()
                refreshNativeChatHeader()
            } catch (_: Throwable) {}
        }

        @JavascriptInterface
        fun onAutoApproved(label: String) {
            sessionApproveCount++
            val slotName = AppStore.getSlot(this@BaseAccountActivity, activeSlotId)?.name ?: "Akun $activeSlotId"
            AppStore.addAutoApproveLog(this@BaseAccountActivity, AutoApproveLog(activeSlotId, slotName, label))
            SlotLauncher.notifySlotUpdated(this@BaseAccountActivity, activeSlotId)
            if (AppStore.getSettings(this@BaseAccountActivity).autoApproveVisualHud) {
                showApproveHud("✓ Auto Approve: \"$label\" (#$sessionApproveCount)")
            }
        }

        @JavascriptInterface
        fun onBroadcastResult(success: Boolean, detail: String) {
            AppStore.setBroadcastStatus(this@BaseAccountActivity, activeSlotId, if (success) "SENT" else "FAILED", detail)
        }

        @JavascriptInterface
        fun onTalkSent(roomId: String, reqId: String, success: Boolean, detail: String) {
            if (!success) {
                val slotName = AppStore.getSlot(this@BaseAccountActivity, activeSlotId)?.name ?: "Akun $activeSlotId"
                AppStore.addMiuseTalkMessage(
                    this@BaseAccountActivity,
                    MiuseTalkMessage(UUID.randomUUID().toString(), roomId, "Sistem Miuse", "$slotName: $detail")
                )
                SlotLauncher.notifyTalkUpdated(this@BaseAccountActivity, roomId)
            }
        }

        @JavascriptInterface
        fun onTalkStatus(roomId: String, statusText: String) {
            val slotName = AppStore.getSlot(this@BaseAccountActivity, activeSlotId)?.name ?: "Akun $activeSlotId"
            SlotLauncher.notifyTalkStatus(this@BaseAccountActivity, roomId, "$slotName $statusText")
        }

        @JavascriptInterface
        fun onTalkStream(roomId: String, reqId: String, partialText: String) {
            emitTalkStream(roomId, reqId, partialText)
        }

        @JavascriptInterface
        fun onTalkReply(roomId: String, reqId: String, replyText: String) {
            emitTalkFinalReply(roomId, reqId, replyText)
        }

        @JavascriptInterface
        fun onStateProbe(jsonStr: String) {
            try {
                val o = JSONObject(jsonStr)
                val loggedIn = o.optBoolean("loggedIn", false)
                val leftPct = o.optInt("leftPercent", -1)
                val usedPct = o.optInt("usedPercent", -1)
                val label = o.optString("tokenLabel", "")
                val limit = o.optString("tokenLimit", "")
                val extra = o.optString("extraTokens", "")
                val plan = o.optString("planName", "")
                val reset = o.optString("resetText", "")
                val vmId = o.optString("vmId", "").trim()
                val emailFound = o.optString("email", "").trim()
                val tail = o.optString("tailSig", "")
                val gotTokenData = leftPct >= 0 || label.isNotBlank() || extra.isNotBlank() || vmId.isNotBlank()

                AppStore.updateSlot(this@BaseAccountActivity, activeSlotId) {
                    it.copy(
                        isLoggedIn = loggedIn || it.isLoggedIn,
                        isWarm = true,
                        weeklyTokenPercent = if (leftPct >= 0) leftPct else it.weeklyTokenPercent,
                        weeklyTokenUsedPercent = if (usedPct >= 0) usedPct else it.weeklyTokenUsedPercent,
                        weeklyTokenLeft = if (label.isNotBlank()) label else it.weeklyTokenLeft,
                        weeklyTokenLimit = if (limit.isNotBlank()) limit else it.weeklyTokenLimit,
                        extraTokensLeft = if (extra.isNotBlank()) extra else it.extraTokensLeft,
                        planName = if (plan.isNotBlank()) plan else it.planName,
                        weeklyResetText = if (reset.isNotBlank()) reset else it.weeklyResetText,
                        vmId = if (vmId.isNotBlank()) vmId else it.vmId,
                        email = if (emailFound.isNotBlank() && it.email.isBlank()) emailFound else it.email,
                        tokenSyncTs = if (gotTokenData) System.currentTimeMillis() else it.tokenSyncTs
                    )
                }
                if (gotTokenData || (loggedIn && !wasLoggedInSession)) {
                    SlotLauncher.notifySlotUpdated(this@BaseAccountActivity, activeSlotId)
                    refreshFloatingHandleBadge()
                    refreshNativeChatHeader()
                }
                if (loggedIn && !wasLoggedInSession) {
                    wasLoggedInSession = true
                    val latestSlot = AppStore.getSlot(this@BaseAccountActivity, activeSlotId)
                    if (!autoSyncUsageTriggered && (latestSlot == null || latestSlot.weeklyTokenPercent < 0)) {
                        autoSyncUsageTriggered = true
                        runOnUiThread {
                            if (::webView.isInitialized) {
                                webView.evaluateJavascript(AutoApproveJsEngine.SILENT_USAGE_FETCH_JS, null)
                                mainHandler.postDelayed({
                                    val stillEmpty = (AppStore.getSlot(this@BaseAccountActivity, activeSlotId)?.weeklyTokenPercent ?: -1) < 0
                                    if (stillEmpty && !isFinishing && ::webView.isInitialized) {
                                        webView.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null)
                                    }
                                }, 2500L)
                            }
                        }
                    }
                }
                if (lastTailSig.isNotBlank() && tail.isNotBlank() && tail != lastTailSig && loggedIn) {
                    val slotName = AppStore.getSlot(this@BaseAccountActivity, activeSlotId)?.name ?: "Akun $activeSlotId"
                    notifyNewMessage(slotName, tail.takeLast(80))
                }
                if (tail.isNotBlank()) lastTailSig = tail
            } catch (_: Throwable) {}
        }
    }

    private fun cleanupAllResources() {
        stopBrowserAgent(silent = true)
        stopTalkWatcher()
        if (::webView.isInitialized) webView.allowHide = true
        browserTabs.forEach { try { it.destroy() } catch (_: Throwable) {} }
        browserTabs.clear()
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Throwable) {}
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (quickModalOverlay != null) toggleQuickOverlay()
        else if (isBrowserAgentActive) stopBrowserAgent(silent = false)
        else if (currentViewMode != VIEW_MODE_MUSE && ::browserWebView.isInitialized && browserWebView.canGoBack()) browserWebView.goBack()
        else if (currentViewMode != VIEW_MODE_MUSE) setViewMode(VIEW_MODE_MUSE)
        else if (::webView.isInitialized && webView.canGoBack()) webView.goBack()
        else moveTaskToBack(true)
    }

    override fun onDestroy() {
        cleanupAllResources()
        mainHandler.removeCallbacks(probeRunnable)
        mainHandler.removeCallbacks(hideHudRunnable)
        try { unregisterReceiver(slotReceiver) } catch (_: Throwable) {}
        AppStore.updateSlot(this, activeSlotId) { it.copy(isWarm = false) }
        super.onDestroy()
    }
}
