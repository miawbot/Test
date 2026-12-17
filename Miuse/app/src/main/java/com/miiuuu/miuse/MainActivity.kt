package com.miiuuu.miuse

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.security.AppLockManager
import com.miiuuu.miuse.service.KeepAliveService
import com.miiuuu.miuse.slot.AutoApproveJsEngine
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.FloatingDockNav
import com.miiuuu.miuse.ui.components.MotionKit
import com.miiuuu.miuse.ui.tabs.AccountOnboardingActivity
import com.miiuuu.miuse.ui.tabs.AkunTabView
import com.miiuuu.miuse.ui.tabs.MonitorTabView
import com.miiuuu.miuse.ui.tabs.SesiTabView
import com.miiuuu.miuse.ui.tabs.SettingsTabView
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.Lang
import com.miiuuu.miuse.ui.theme.ThemeEngine
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private var currentTab = 0
    private var lastTab = 0
    private var monitorChartMode = 0
    private var topInsetPx = 0
    private var bottomInsetPx = 0
    private var lastLiveDigest = ""

    // Account search/filter/sort & live double-tap quota check state
    private var accountSearchQuery = ""
    private var accountFilterMode = 0
    private var accountSortMode = 0
    private val checkingQuotaSet = mutableSetOf<Int>()
    private var headlessQuotaWebView: WebView? = null
    private var headlessQuotaSlotId: Int = -1

    private lateinit var bgView: AuroraBackgroundView
    private lateinit var tabHost: FrameLayout
    private lateinit var dockWrapper: FrameLayout
    private lateinit var dockNav: FloatingDockNav

    private val slotUpdatedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == SlotLauncher.ACTION_SLOT_UPDATED && currentTab in 0..2) {
                val sid = intent.getIntExtra(SlotLauncher.EXTRA_SLOT_ID, -1)
                if (sid > 0) checkingQuotaSet.remove(sid)
                refreshDock(animate = false)
                renderCurrentTab(direction = 0, animateStagger = false)
            }
        }
    }

    private val liveHandler = Handler(Looper.getMainLooper())
    private val liveSyncRunnable = object : Runnable {
        override fun run() {
            if (currentTab in 0..2) {
                val slots = AppStore.syncLiveWarmStates(this@MainActivity)
                val digest = slots.joinToString("|") {
                    "${it.slotId}:${it.isWarm}:${it.isLoggedIn}:${it.weeklyTokenPercent}:${it.weeklyTokenLeft}:${it.weeklyResetText}:${it.vmId}:${it.promptCountToday}:${it.lastActiveTs / 30000}"
                } + "#${AppStore.getTotalOpens(this@MainActivity)}#${AppStore.getTotalPrompts(this@MainActivity)}#${checkingQuotaSet.size}"
                if (lastLiveDigest.isNotEmpty() && digest != lastLiveDigest) {
                    lastLiveDigest = digest
                    refreshDock(animate = false)
                    renderCurrentTab(direction = 0, animateStagger = false)
                } else if (lastLiveDigest.isEmpty()) {
                    lastLiveDigest = digest
                }
            }
            liveHandler.postDelayed(this, 2200L)
        }
    }

    private val customWallpaperPicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            try {
                val dest = File(filesDir, "custom_wallpaper.jpg")
                contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                val cur = AppStore.getSettings(this)
                AppStore.saveSettings(this, cur.copy(wallpaper = "custom", customWallpaperUri = dest.absolutePath))
                Toast.makeText(this, Lang.t(this, "Custom wallpaper diterapkan!", "Custom wallpaper applied!"), Toast.LENGTH_SHORT).show()
                refreshAll(animateStagger = false)
            } catch (e: Throwable) {
                Toast.makeText(this, "Gagal memuat gambar: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val backupExportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val payload = AppStore.exportFullBackupJson(this)
                contentResolver.openOutputStream(uri)?.use { out -> out.write(payload.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(this, "Backup Miuse berhasil disimpan!", Toast.LENGTH_LONG).show()
            } catch (e: Throwable) {
                Toast.makeText(this, "Gagal ekspor backup: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val backupImportLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (AppStore.importFullBackupJson(this, raw)) {
                    Toast.makeText(this, "Backup berhasil dipulihkan!", Toast.LENGTH_LONG).show()
                    refreshAll(animateStagger = true)
                } else {
                    Toast.makeText(this, "File bukan backup Miuse yang valid.", Toast.LENGTH_LONG).show()
                }
            } catch (e: Throwable) {
                Toast.makeText(this, "Gagal memulihkan backup: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private val akunHost = object : AkunTabView.Host {
        override var searchQuery: String
            get() = accountSearchQuery
            set(value) { accountSearchQuery = value }
        override var filterMode: Int
            get() = accountFilterMode
            set(value) { accountFilterMode = value }
        override var sortMode: Int
            get() = accountSortMode
            set(value) { accountSortMode = value }
        override val checkingQuotaIds: Set<Int>
            get() = checkingQuotaSet
        override fun openAccountOnboarding() {
            startActivity(Intent(this@MainActivity, AccountOnboardingActivity::class.java))
        }
        override fun openBackupImport() {
            backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
        override fun openSlotOptionsDialog(slotId: Int, currentName: String) = showSlotOptionsDialog(slotId, currentName)
        override fun onLayoutToggled() = renderCurrentTab(direction = 0, animateStagger = true)
        override fun onPrivacyToggled() = renderCurrentTab(direction = 0, animateStagger = false)
        override fun onDoubleTapCheckQuota(slotId: Int) = checkSlotQuotaInPlace(slotId)
    }

    private val monitorHost = object : MonitorTabView.Host {
        override var chartMode: Int
            get() = monitorChartMode
            set(value) { monitorChartMode = value }
        override fun requestRerender() = renderCurrentTab(direction = 0, animateStagger = false)
        override fun openQuickNoteDialog() = showQuickNoteDialog()
    }

    private val settingsHost = object : SettingsTabView.Host {
        override fun onSettingsChanged() = refreshAll(animateStagger = false)
        override fun openCustomWallpaperPicker() = customWallpaperPicker.launch("image/*")
        override fun openSetPinDialog() = showSetPinDialog()
        override fun openBackupExport() {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            backupExportLauncher.launch("Miuse_Backup_$stamp.json")
        }
        override fun openBackupImport() {
            backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
        override fun openAboutDialog() = showAboutDialog()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentTab = intent.getIntExtra("open_tab", 0).coerceIn(0, 3)
        lastTab = currentTab

        ContextCompat.registerReceiver(
            this,
            slotUpdatedReceiver,
            IntentFilter(SlotLauncher.ACTION_SLOT_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        if (AppStore.getSettings(this).keepSlotsAlive) {
            try { ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java)) } catch (_: Throwable) {}
        }
        buildRoot()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tab = intent.getIntExtra("open_tab", -1)
        if (tab in 0..3) {
            val dir = if (tab > currentTab) 1 else if (tab < currentTab) -1 else 0
            currentTab = tab
            lastTab = tab
            refreshDock(animate = true)
            renderCurrentTab(direction = dir, animateStagger = true)
        }
    }

    override fun onResume() {
        super.onResume()
        if (AppLockManager.launchLockIfNeeded(this)) return
        refreshAll(animateStagger = false)
        liveHandler.removeCallbacks(liveSyncRunnable)
        liveHandler.postDelayed(liveSyncRunnable, 2200L)
    }

    override fun onPause() {
        liveHandler.removeCallbacks(liveSyncRunnable)
        super.onPause()
    }

    override fun onDestroy() {
        try { unregisterReceiver(slotUpdatedReceiver) } catch (_: Throwable) {}
        try { headlessQuotaWebView?.destroy() } catch (_: Throwable) {}
        headlessQuotaWebView = null
        super.onDestroy()
    }

    private fun buildRoot() {
        val d = resources.displayMetrics.density
        val root = FrameLayout(this)

        bgView = AuroraBackgroundView(this)
        root.addView(bgView)

        tabHost = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        root.addView(tabHost)

        dockWrapper = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.BOTTOM
                setMargins((14 * d).toInt(), 0, (14 * d).toInt(), (16 * d).toInt())
            }
        }
        dockNav = FloatingDockNav(this) { newTab ->
            val dir = if (newTab > currentTab) 1 else if (newTab < currentTab) -1 else 0
            lastTab = currentTab
            currentTab = newTab
            AppStore.syncLiveWarmStates(this)
            refreshDock(animate = true)
            renderCurrentTab(direction = dir, animateStagger = true)
        }.apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (64 * d).toInt())
        }
        dockWrapper.addView(dockNav)
        root.addView(dockWrapper)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (sys.top != topInsetPx || sys.bottom != bottomInsetPx) {
                topInsetPx = sys.top
                bottomInsetPx = sys.bottom
                val lp = dockWrapper.layoutParams as FrameLayout.LayoutParams
                lp.bottomMargin = bottomInsetPx + (10 * d).toInt()
                dockWrapper.layoutParams = lp
                renderCurrentTab(direction = 0, animateStagger = false)
            }
            insets
        }

        setContentView(root)
        refreshAll(animateStagger = true)
    }

    private fun refreshAll(animateStagger: Boolean) {
        AppStore.syncLiveWarmStates(this)
        val s = AppStore.getSettings(this)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !s.darkMode
            isAppearanceLightNavigationBars = !s.darkMode
        }
        bgView.refresh()
        refreshDock(animate = false)
        renderCurrentTab(direction = 0, animateStagger = animateStagger)
    }

    private fun refreshDock(animate: Boolean) {
        val c = ThemeEngine.colors(this)
        val warmCount = AppStore.getSlots(this).count { it.isWarm }
        dockNav.applyStyle(c, warmCount, currentTab, animateIndicator = animate)
    }

    private fun renderCurrentTab(direction: Int, animateStagger: Boolean) {
        tabHost.removeAllViews()
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val d = resources.displayMetrics.density
        val padTop = if (topInsetPx > 0) topInsetPx + (14 * d).toInt() else (44 * d).toInt()
        val padBot = bottomInsetPx + (108 * d).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipChildren = false
            clipToPadding = false
            setPadding((18 * d).toInt(), padTop, (18 * d).toInt(), padBot)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        when (currentTab) {
            0 -> AkunTabView.build(this, container, akunHost)
            1 -> MonitorTabView.build(this, container, monitorHost)
            2 -> SesiTabView.build(this, container) { refreshAll(animateStagger = false) }
            else -> SettingsTabView.build(this, container, settingsHost)
        }
        scroll.addView(container)
        tabHost.addView(scroll)

        if (direction != 0 || animateStagger) {
            MotionKit.animateTabEntrance(scroll, direction)
            if (animateStagger) MotionKit.staggerChildren(container, stepDelayMs = 34L)
        }
    }

    // ==================== DOUBLE-TAP IN-PLACE QUOTA CHECK ENGINE ====================
    @SuppressLint("SetJavaScriptEnabled")
    private fun checkSlotQuotaInPlace(slotId: Int) {
        val slot = AppStore.getSlot(this, slotId) ?: return
        checkingQuotaSet.add(slotId)
        renderCurrentTab(direction = 0, animateStagger = false)
        Toast.makeText(this, "Mengecek kuota ${slot.name}...", Toast.LENGTH_SHORT).show()

        if (slot.isWarm) {
            SlotLauncher.triggerUsageSync(this, slotId)
            liveHandler.postDelayed({
                if (checkingQuotaSet.remove(slotId)) {
                    renderCurrentTab(direction = 0, animateStagger = false)
                }
            }, 6500L)
            return
        }

        // Cold slot: run silent headless probe using its saved cookies right in background!
        if (slot.lastCookies.isBlank()) {
            checkingQuotaSet.remove(slotId)
            renderCurrentTab(direction = 0, animateStagger = false)
            Toast.makeText(this, "${slot.name} belum login — membuka akun...", Toast.LENGTH_SHORT).show()
            SlotLauncher.openSlot(this, slotId, syncUsageNow = true)
            return
        }

        try { headlessQuotaWebView?.destroy() } catch (_: Throwable) {}
        headlessQuotaSlotId = slotId
        val targetUrl = slot.url.ifBlank { "https://muse.ai" }

        val wv = WebView(this).apply {
            visibility = View.GONE
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                userAgentString = userAgentString.replace("; wv", "")
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().removeAllCookies(null)
            slot.lastCookies.split(";").forEach { pair ->
                val t = pair.trim()
                if (t.contains("=")) CookieManager.getInstance().setCookie(targetUrl, t)
            }
            CookieManager.getInstance().flush()
            addJavascriptInterface(HeadlessQuotaBridge(slotId), "MiuseBridge")
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    view?.evaluateJavascript(AutoApproveJsEngine.TOKEN_NETWORK_SNIFFER_JS, null)
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(AutoApproveJsEngine.TOKEN_NETWORK_SNIFFER_JS, null)
                    view?.evaluateJavascript(AutoApproveJsEngine.SILENT_USAGE_FETCH_JS, null)
                    view?.evaluateJavascript(AutoApproveJsEngine.PROBE_STATE_JS, null)
                    liveHandler.postDelayed({
                        view?.evaluateJavascript(AutoApproveJsEngine.ACTIVE_SYNC_USAGE_JS, null)
                    }, 1200L)
                }
            }
        }
        headlessQuotaWebView = wv
        wv.loadUrl(targetUrl)

        liveHandler.postDelayed({
            if (checkingQuotaSet.remove(slotId)) {
                renderCurrentTab(direction = 0, animateStagger = false)
            }
            if (headlessQuotaSlotId == slotId) {
                try { headlessQuotaWebView?.destroy() } catch (_: Throwable) {}
                headlessQuotaWebView = null
            }
        }, 9000L)
    }

    inner class HeadlessQuotaBridge(private val slotId: Int) {
        @JavascriptInterface
        fun onTokenDataLive(jsonStr: String) {
            applyHeadlessQuotaJson(slotId, jsonStr)
        }
        @JavascriptInterface
        fun onStateProbe(jsonStr: String) {
            applyHeadlessQuotaJson(slotId, jsonStr)
        }
    }

    private fun applyHeadlessQuotaJson(slotId: Int, jsonStr: String) {
        try {
            val o = JSONObject(jsonStr)
            val leftPct = o.optInt("leftPercent", -1)
            val usedPct = o.optInt("usedPercent", -1)
            val label = o.optString("tokenLabel", "")
            val extra = o.optString("extraTokens", "")
            val plan = o.optString("planName", "")
            val reset = o.optString("resetText", "")
            val vmId = o.optString("vmId", "").trim()
            val email = o.optString("email", "").trim()
            if (leftPct < 0 && usedPct < 0 && label.isBlank() && vmId.isBlank()) return

            AppStore.updateSlot(this, slotId) {
                it.copy(
                    isLoggedIn = true,
                    weeklyTokenPercent = if (leftPct >= 0) leftPct else it.weeklyTokenPercent,
                    weeklyTokenUsedPercent = if (usedPct >= 0) usedPct else it.weeklyTokenUsedPercent,
                    weeklyTokenLeft = if (label.isNotBlank()) label else it.weeklyTokenLeft,
                    extraTokensLeft = if (extra.isNotBlank()) extra else it.extraTokensLeft,
                    planName = if (plan.isNotBlank()) plan else it.planName,
                    weeklyResetText = if (reset.isNotBlank()) reset else it.weeklyResetText,
                    vmId = if (vmId.isNotBlank()) vmId else it.vmId,
                    email = if (email.isNotBlank() && it.email.isBlank()) email else it.email,
                    tokenSyncTs = System.currentTimeMillis()
                )
            }
            runOnUiThread {
                checkingQuotaSet.remove(slotId)
                val updated = AppStore.getSlot(this, slotId)
                val usedVal = if (usedPct >= 0) usedPct else if (leftPct >= 0) 100 - leftPct else -1
                if (usedVal >= 0) {
                    Toast.makeText(this, "✓ ${updated?.name ?: "Akun"}: Used $usedVal% (Sisa ${100 - usedVal}%)", Toast.LENGTH_SHORT).show()
                }
                renderCurrentTab(direction = 0, animateStagger = false)
            }
        } catch (_: Throwable) {}
    }

    // ==================== DIALOGS ====================
    private fun showQuickNoteDialog() {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((18 * d).toInt(), (10 * d).toInt(), (18 * d).toInt(), (4 * d).toInt()) }
        val et = EditText(this).apply {
            hint = "Tulis catatan, link tugas, atau snippet lintas semua slot..."
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
            setText(AppStore.getQuickNote(this@MainActivity))
        }
        box.addView(et)
        AlertDialog.Builder(this)
            .setTitle("Catatan Cepat (Lintas Semua Slot)")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                AppStore.saveQuickNote(this, et.text.toString())
                Toast.makeText(this, "Catatan disimpan!", Toast.LENGTH_SHORT).show()
                refreshAll(animateStagger = false)
            }
            .setNeutralButton("Salin") { _, _ ->
                val txt = et.text.toString()
                AppStore.saveQuickNote(this, txt)
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("catatan_miuse", txt))
                Toast.makeText(this, "Catatan disalin!", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Tutup", null)
            .show()
    }

    private fun showAboutDialog() {
        val slots = AppStore.getSlots(this)
        val warm = slots.count { it.isWarm }
        val st = AppStore.getSettings(this)
        AlertDialog.Builder(this)
            .setTitle("Miuse v5.1.0")
            .setMessage("Kapasitas akun UNLIMITED, registrasi OTP native + Auto-VM, cek kuota double-tap, header chat native, filter & privasi sensor, tampilan Neo-Editorial Bento + Doraemon, 100% lokal.\n\n• Total Akun: ${slots.size} (∞ Unlimited)\n• Tab Hangat: $warm\n• Auto Approve: ${if (st.autoApproveMaster) "AKTIF" else "MATI"}\n• Browser In-App Agent: ${if (st.inAppBrowserAgentEnabled) "AKTIF" else "MATI"}")
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun showSetPinDialog() {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (4 * d).toInt()) }
        val p1 = EditText(this).apply { hint = "Masukkan PIN (4-6 angka)"; inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        val p2 = EditText(this).apply { hint = "Ulangi PIN"; inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        box.addView(p1); box.addView(p2)
        AlertDialog.Builder(this)
            .setTitle("Atur PIN Kunci Miuse")
            .setView(box)
            .setPositiveButton("Aktifkan") { _, _ ->
                val v1 = p1.text.toString().trim()
                val v2 = p2.text.toString().trim()
                if (v1.length !in 4..6 || v1 != v2) {
                    Toast.makeText(this, "PIN harus 4-6 angka dan cocok keduanya.", Toast.LENGTH_LONG).show()
                    refreshAll(animateStagger = false)
                } else {
                    AppStore.saveSettings(this, AppStore.getSettings(this).copy(appLockEnabled = true, appLockPinHash = AppLockManager.hashPin(v1)))
                    AppLockManager.markUnlocked()
                    Toast.makeText(this, "Kunci Aplikasi PIN aktif!", Toast.LENGTH_SHORT).show()
                    refreshAll(animateStagger = false)
                }
            }
            .setNegativeButton("Batal") { _, _ -> refreshAll(animateStagger = false) }
            .show()
    }

    private fun showUserAgentDialog(slotId: Int, currentName: String) {
        val slot = AppStore.getSlot(this, slotId) ?: return
        val profiles = listOf(
            "mobile_android" to "Android Mobile (Bawaan)",
            "mobile_ios" to "iPhone Safari (iOS 18)",
            "desktop_chrome" to "Desktop Chrome (Windows)",
            "custom" to "Custom User-Agent..."
        )
        val curIdx = profiles.indexOfFirst { it.first == slot.userAgentProfile }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("User-Agent $currentName")
            .setSingleChoiceItems(profiles.map { it.second }.toTypedArray(), curIdx) { dlg, which ->
                val pickedKey = profiles[which].first
                dlg.dismiss()
                if (pickedKey == "custom") {
                    val et = EditText(this).apply { hint = "Tempel string User-Agent kustom..."; setText(slot.customUserAgent) }
                    AlertDialog.Builder(this)
                        .setTitle("Custom User-Agent")
                        .setView(et)
                        .setPositiveButton("Simpan") { _, _ ->
                            AppStore.updateSlot(this, slotId) { it.copy(userAgentProfile = "custom", customUserAgent = et.text.toString().trim()) }
                            SlotLauncher.reloadSlotUserAgent(this, slotId)
                            Toast.makeText(this, "Custom User-Agent diterapkan!", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                } else {
                    AppStore.updateSlot(this, slotId) { it.copy(userAgentProfile = pickedKey) }
                    SlotLauncher.reloadSlotUserAgent(this, slotId)
                    Toast.makeText(this, "User-Agent: ${profiles[which].second}", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun showEditSlotColorDialog(slotId: Int, currentName: String) {
        val names = AppStore.CARD_COLORS.map { it.second }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Pilih Warna Kartu $currentName")
            .setItems(names) { _, which ->
                val hex = AppStore.CARD_COLORS[which].first
                AppStore.updateSlot(this, slotId) { it.copy(cardColorHex = hex) }
                Toast.makeText(this, "Warna kartu diperbarui!", Toast.LENGTH_SHORT).show()
                refreshAll(animateStagger = false)
            }
            .show()
    }

    private fun showSlotOptionsDialog(slotId: Int, currentName: String) {
        val slot = AppStore.getSlot(this, slotId)
        AlertDialog.Builder(this)
            .setTitle(currentName)
            .setItems(arrayOf(
                "Buka Akun",
                "Cek Kuota Sekarang (Di Tempat)",
                "Buka Browser In-App (Split)",
                "Ubah Nama, Email, VM ID & URL",
                "Ganti Warna Kartu (16 Warna)",
                "Tandai / Lepas Tag Meta",
                "User-Agent Browser Slot",
                "Bersihkan Cache (Aman Cookie)",
                "Salin Cookie / VM ID",
                "Tutup Tab RAM (Simpan Cookie)",
                "Hapus Akun"
            )) { _, which ->
                when (which) {
                    0 -> SlotLauncher.openSlot(this, slotId)
                    1 -> checkSlotQuotaInPlace(slotId)
                    2 -> SlotLauncher.openSlot(this, slotId, openBrowserUrl = slot?.lastBrowserUrl?.ifBlank { "https://pr.social" } ?: "https://pr.social")
                    3 -> {
                        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 20, 48, 8) }
                        val nEt = EditText(this).apply { hint = "Nama akun"; setText(slot?.name ?: currentName) }
                        val eEt = EditText(this).apply { hint = "Email akun"; setText(slot?.email ?: "") }
                        val vEt = EditText(this).apply { hint = "VM ID (opsional)"; setText(slot?.vmId ?: "") }
                        val uEt = EditText(this).apply { hint = "URL target"; setText(slot?.url ?: "https://muse.ai") }
                        box.addView(nEt); box.addView(eEt); box.addView(vEt); box.addView(uEt)
                        AlertDialog.Builder(this)
                            .setTitle("Ubah $currentName")
                            .setView(box)
                            .setPositiveButton("Simpan") { _, _ ->
                                AppStore.updateSlot(this, slotId) {
                                    it.copy(
                                        name = nEt.text.toString().trim().ifBlank { it.name },
                                        email = eEt.text.toString().trim(),
                                        vmId = vEt.text.toString().trim(),
                                        url = uEt.text.toString().trim().ifBlank { it.url }
                                    )
                                }
                                Toast.makeText(this, "Perubahan disimpan!", Toast.LENGTH_SHORT).show()
                                refreshAll(animateStagger = false)
                            }
                            .setNegativeButton("Batal", null)
                            .show()
                    }
                    4 -> showEditSlotColorDialog(slotId, currentName)
                    5 -> {
                        val nextTag = if (slot?.accountTag == "meta") "muse" else "meta"
                        AppStore.updateSlot(this, slotId) { it.copy(accountTag = nextTag, savedMetaTs = if (nextTag == "meta") System.currentTimeMillis() else 0L) }
                        Toast.makeText(this, if (nextTag == "meta") "Ditandai sebagai akun Meta!" else "Tag Meta dilepas.", Toast.LENGTH_SHORT).show()
                        refreshAll(animateStagger = false)
                    }
                    6 -> showUserAgentDialog(slotId, currentName)
                    7 -> {
                        SlotLauncher.clearSlotCache(this, slotId)
                        Toast.makeText(this, "Cache $currentName dibersihkan (cookie aman)!", Toast.LENGTH_SHORT).show()
                    }
                    8 -> {
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val vm = slot?.vmId.orEmpty()
                        val ck = slot?.lastCookies.orEmpty()
                        if (vm.isNotBlank() && ck.isNotBlank()) {
                            AlertDialog.Builder(this)
                                .setTitle("Salin Data $currentName")
                                .setItems(arrayOf("Salin VM ID ($vm)", "Salin Cookie Login")) { _, pick ->
                                    if (pick == 0) {
                                        cm.setPrimaryClip(ClipData.newPlainText("vm_id", vm))
                                        Toast.makeText(this, "VM ID disalin!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        cm.setPrimaryClip(ClipData.newPlainText("cookie_$currentName", ck))
                                        Toast.makeText(this, "Cookie disalin!", Toast.LENGTH_SHORT).show()
                                    }
                                }.show()
                        } else if (vm.isNotBlank()) {
                            cm.setPrimaryClip(ClipData.newPlainText("vm_id", vm))
                            Toast.makeText(this, "VM ID disalin!", Toast.LENGTH_SHORT).show()
                        } else if (ck.isNotBlank()) {
                            cm.setPrimaryClip(ClipData.newPlainText("cookie_$currentName", ck))
                            Toast.makeText(this, "Cookie $currentName disalin!", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, "Belum ada cookie atau VM ID tersimpan.", Toast.LENGTH_SHORT).show()
                        }
                    }
                    9 -> {
                        SlotLauncher.killSlotRam(this, slotId)
                        AppStore.updateSlot(this, slotId) { it.copy(isWarm = false) }
                        Toast.makeText(this, "Tab RAM $currentName ditutup.", Toast.LENGTH_SHORT).show()
                        refreshAll(animateStagger = false)
                    }
                    10 -> {
                        SlotLauncher.killSlotRam(this, slotId)
                        AppStore.deleteSlot(this, slotId)
                        Toast.makeText(this, "$currentName dihapus.", Toast.LENGTH_SHORT).show()
                        refreshAll(animateStagger = false)
                    }
                }
            }
            .show()
    }
}
