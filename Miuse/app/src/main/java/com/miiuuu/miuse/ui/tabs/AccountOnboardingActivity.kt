package com.miiuuu.miuse.ui.tabs

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.slot.AutoApproveJsEngine
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MotionKit
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import org.json.JSONObject

class AccountOnboardingActivity : AppCompatActivity() {

    private var modeTab = 0 // 0 = Daftar/Login OTP Native, 1 = Tambah Manual URL
    private var selectedColorHex = AppStore.CARD_COLORS.first().first
    private var selectedTag = "muse" // muse | meta
    private var currentStep = 0 // 0 = Form, 1 = OTP, 2 = Profile, 3 = Preparing VM / Ready
    private var detectedVmId = ""
    private var targetEmail = ""
    private var targetName = ""
    private var showWebPreview = false
    private var completed = false

    private lateinit var stepHost: FrameLayout
    private lateinit var webPreviewWrap: FrameLayout
    private lateinit var hiddenWebView: WebView
    private lateinit var statusLineTv: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var toggleWebBtn: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var probeRunning = false
    private val stageProbeRunnable = object : Runnable {
        override fun run() {
            if (!probeRunning || isFinishing || completed || !::hiddenWebView.isInitialized) return
            hiddenWebView.evaluateJavascript(AutoApproveJsEngine.ONBOARDING_STAGE_PROBE_JS) { raw ->
                try {
                    val unescaped = JSONObject("{\"v\":$raw}").optString("v", "{}")
                    val o = JSONObject(unescaped)
                    val stage = o.optString("stage", "LOADING")
                    val vm = o.optString("vmId", "").trim()
                    if (vm.isNotBlank()) detectedVmId = vm

                    when (stage) {
                        "OTP" -> {
                            if (currentStep == 0) {
                                currentStep = 1
                                updateStatus("Kode OTP terkirim! Masukkan 6 digit kode dari emailmu.", loading = false)
                                renderStep()
                            }
                        }
                        "PROFILE" -> {
                            if (currentStep != 2) {
                                currentStep = 2
                                updateStatus("Akun baru terdeteksi — lengkapi profil singkat di bawah.", loading = false)
                                renderStep()
                            }
                        }
                        "PREPARING_VM" -> {
                            if (currentStep != 3) {
                                currentStep = 3
                                renderStep()
                            }
                            updateStatus("Menyiapkan VM & mengklik Continue otomatis...", loading = true)
                        }
                        "READY" -> {
                            finishOnboardingAndOpen()
                            return@evaluateJavascript
                        }
                    }
                } catch (_: Throwable) {}
                if (probeRunning && !completed) {
                    handler.postDelayed(this, 1600L)
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val existingCount = AppStore.getSlots(this).size
        selectedColorHex = AppStore.CARD_COLORS[existingCount % AppStore.CARD_COLORS.size].first
        buildShell()
        renderStep()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildShell() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (42 * d).toInt(), (18 * d).toInt(), (18 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(outer) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding((18 * d).toInt(), sys.top + (14 * d).toInt(), (18 * d).toInt(), sys.bottom + (16 * d).toInt())
            insets
        }

        // Top Bar
        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, (12 * d).toInt())
        }
        hdr.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK, 40) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (12 * d).toInt()
        })
        val tCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        tCol.addView(TextView(this).apply {
            text = "Tambah Akun Baru"
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
        })
        tCol.addView(TextView(this).apply {
            text = "KAPASITAS UNLIMITED · OTP NATIVE & AUTO-VM"
            textSize = 9.5f
            letterSpacing = 0.1f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.accent)
        })
        hdr.addView(tCol)

        toggleWebBtn = TextView(this).apply {
            text = "Lihat Web"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
            setPadding((10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt())
            setOnClickListener {
                UiKit.haptic(this)
                showWebPreview = !showWebPreview
                toggleWebBtn.text = if (showWebPreview) "Sembunyi" else "Lihat Web"
                webPreviewWrap.visibility = if (showWebPreview) View.VISIBLE else View.GONE
            }
        }
        hdr.addView(toggleWebBtn)
        outer.addView(hdr)

        // Status banner + slim progress bar
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 16f, d)
            setPadding((13 * d).toInt(), (9 * d).toInt(), (13 * d).toInt(), (9 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
        }
        statusLineTv = TextView(this).apply {
            text = "Isi nama, email, & pilih warna kartu — atau pilih tab Manual."
            textSize = 12f
            setTextColor(c.textSecondary)
        }
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (4 * d).toInt()).apply { topMargin = (6 * d).toInt() }
        }
        statusCard.addView(statusLineTv)
        statusCard.addView(progressBar)
        outer.addView(statusCard)

        // Collapsible WebView preview (runs headless when hidden, can be revealed anytime for CAPTCHA)
        webPreviewWrap = FrameLayout(this).apply {
            visibility = View.GONE
            background = ThemeEngine.glassCard(c, 16f, d)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (240 * d).toInt()).apply { bottomMargin = (10 * d).toInt() }
        }
        hiddenWebView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                userAgentString = userAgentString.replace("; wv", "")
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(AutoApproveJsEngine.TOKEN_NETWORK_SNIFFER_JS, null)
                }
            }
        }
        UiKit.clipRounded(hiddenWebView, 14f)
        webPreviewWrap.addView(hiddenWebView)
        outer.addView(webPreviewWrap)

        // Step Form Host inside ScrollView
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        stepHost = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        scroll.addView(stepHost)
        outer.addView(scroll)

        root.addView(outer)
        setContentView(root)
    }

    private fun updateStatus(msg: String, loading: Boolean) {
        runOnUiThread {
            statusLineTv.text = msg
            progressBar.visibility = if (loading) View.VISIBLE else View.GONE
        }
    }

    private fun renderStep() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        stepHost.removeAllViews()

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        when (currentStep) {
            0 -> buildStep0Form(col)
            1 -> buildStep1Otp(col)
            2 -> buildStep2Profile(col)
            else -> buildStep3PreparingVm(col)
        }

        stepHost.addView(col)
        MotionKit.animateTabEntrance(col, 0)
    }

    private fun buildStep0Form(col: LinearLayout) {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)

        // Mode Switcher: OTP Native vs Manual URL
        col.addView(UiKit.segmentedRow(this, c, "OTP Native", MiuseIcon.BOLT, "Manual URL", MiuseIcon.GLOBE, modeTab == 0) { isOtp ->
            modeTab = if (isOtp) 0 else 1
            renderStep()
        }.apply { (layoutParams as LinearLayout.LayoutParams).bottomMargin = (12 * d).toInt() })

        // Live Preview Card (shows chosen color, name, email & tag immediately!)
        val previewCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.pillDrawable(Color.parseColor(selectedColorHex), Color.parseColor("#33FFFFFF"), 20f, d)
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val prevAvatar = TextView(this).apply {
            text = targetName.ifBlank { "M" }.take(1).uppercase()
            textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor(selectedColorHex)); gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(Color.WHITE, Color.TRANSPARENT, 14f, d)
            layoutParams = LinearLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt()).apply { marginEnd = (12 * d).toInt() }
        }
        val prevText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        val prevTitle = TextView(this).apply { text = targetName.ifBlank { "Akun Baru" }; textSize = 15.5f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) }
        val prevSub = TextView(this).apply { text = targetEmail.ifBlank { "email@contoh.com · ${selectedTag.uppercase()}" }; textSize = 11.5f; setTextColor(Color.parseColor("#E2FFFFFF")) }
        prevText.addView(prevTitle)
        prevText.addView(prevSub)
        previewCard.addView(prevAvatar)
        previewCard.addView(prevText)
        col.addView(previewCard)

        // Form Card
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }

        fun fieldLabel(txt: String) = TextView(this).apply {
            text = txt; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textSecondary)
            setPadding((2 * d).toInt(), (8 * d).toInt(), 0, (5 * d).toInt())
        }
        fun styledEdit(hintTxt: String, initial: String, inputT: Int = InputType.TYPE_CLASS_TEXT) = EditText(this).apply {
            hint = hintTxt; setText(initial); inputType = inputT
            setTextColor(c.textPrimary); setHintTextColor(c.textSecondary); textSize = 14f
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
            setPadding((13 * d).toInt(), (10 * d).toInt(), (13 * d).toInt(), (10 * d).toInt())
        }

        form.addView(fieldLabel("Nama Tampilan"))
        val nameEt = styledEdit("Misal: miu3 / akun-kerja", targetName)
        form.addView(nameEt)

        form.addView(fieldLabel("Email Akun"))
        val emailEt = styledEdit("nama@gmail.com", targetEmail, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        form.addView(emailEt)

        var urlEt: EditText? = null
        if (modeTab == 1) {
            form.addView(fieldLabel("URL Target"))
            urlEt = styledEdit("https://muse.ai", AppStore.getSettings(this).defaultUrl, InputType.TYPE_TEXT_VARIATION_URI)
            form.addView(urlEt)
        }

        // Tag picker: Muse vs Meta
        form.addView(fieldLabel("Kategori / Tag Akun"))
        form.addView(UiKit.segmentedRow(this, c, "Muse", MiuseIcon.SPARKLE, "Meta", MiuseIcon.SHIELD_CHECK, selectedTag == "muse") { isMuse ->
            selectedTag = if (isMuse) "muse" else "meta"
            prevSub.text = emailEt.text.toString().ifBlank { "email@contoh.com" } + " · " + selectedTag.uppercase()
        })

        // 16 Color Swatches Picker
        form.addView(fieldLabel("Warna Kartu (16 Pilihan)"))
        val swScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; setPadding(0, (4 * d).toInt(), 0, (6 * d).toInt()) }
        val swRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        AppStore.CARD_COLORS.forEach { (hex, _) ->
            val picked = hex.equals(selectedColorHex, ignoreCase = true)
            val swatch = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()).apply { marginEnd = (8 * d).toInt() }
                background = if (picked) ThemeEngine.pillDrawable(Color.TRANSPARENT, c.textPrimary, 18f, d) else null
                setPadding((3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt(), (3 * d).toInt())
                isClickable = true
                setOnClickListener {
                    UiKit.haptic(this)
                    selectedColorHex = hex
                    targetName = nameEt.text.toString().trim()
                    targetEmail = emailEt.text.toString().trim()
                    renderStep()
                }
            }
            swatch.addView(View(this).apply {
                background = ThemeEngine.pillDrawable(Color.parseColor(hex), Color.parseColor("#33FFFFFF"), 15f, d)
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            })
            swRow.addView(swatch)
        }
        swScroll.addView(swRow)
        form.addView(swScroll)
        col.addView(form)

        if (modeTab == 0) {
            col.addView(UiKit.pillButton(this, "Kirim Kode OTP ke Email", MiuseIcon.SEND, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 50, textSizeSp = 14.5f) {
                targetName = nameEt.text.toString().trim()
                targetEmail = emailEt.text.toString().trim()
                if (targetEmail.isBlank() || '@' !in targetEmail) {
                    Toast.makeText(this, "Masukkan alamat email yang valid terlebih dahulu.", Toast.LENGTH_SHORT).show()
                    return@pillButton
                }
                startHeadlessOtpFlow()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (8 * d).toInt() } })

            col.addView(UiKit.pillButton(this, "Langsung Buat & Buka WebView", MiuseIcon.PLAY, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 44, textSizeSp = 13f) {
                val created = AppStore.addNewSlot(
                    context = this,
                    customName = nameEt.text.toString().trim(),
                    customUrl = AppStore.getSettings(this).defaultUrl,
                    email = emailEt.text.toString().trim(),
                    cardColorHex = selectedColorHex,
                    accountTag = selectedTag
                )
                SlotLauncher.notifySlotUpdated(this, created.slotId)
                SlotLauncher.openSlot(this, created.slotId)
                finish()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
        } else {
            col.addView(UiKit.pillButton(this, "Simpan & Buka Akun", MiuseIcon.PLUS, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 50, textSizeSp = 14.5f) {
                val created = AppStore.addNewSlot(
                    context = this,
                    customName = nameEt.text.toString().trim(),
                    customUrl = urlEt?.text?.toString()?.trim().orEmpty(),
                    email = emailEt.text.toString().trim(),
                    cardColorHex = selectedColorHex,
                    accountTag = selectedTag
                )
                SlotLauncher.notifySlotUpdated(this, created.slotId)
                SlotLauncher.openSlot(this, created.slotId)
                finish()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
        }
    }

    private fun startHeadlessOtpFlow() {
        updateStatus("Membuka halaman login Muse & mengirim OTP ke $targetEmail...", loading = true)
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        } catch (_: Throwable) {}

        val targetUrl = AppStore.getSettings(this).defaultUrl.ifBlank { "https://muse.ai" }
        hiddenWebView.loadUrl(targetUrl)

        var tries = 0
        val emailInjector = object : Runnable {
            override fun run() {
                if (isFinishing || completed) return
                tries++
                hiddenWebView.evaluateJavascript(AutoApproveJsEngine.buildFillEmailAndSendOtpScript(targetEmail)) { raw ->
                    try {
                        val unescaped = JSONObject("{\"v\":$raw}").optString("v", "{}")
                        val o = JSONObject(unescaped)
                        if (o.optBoolean("ok", false)) {
                            updateStatus("OTP dikirim ke $targetEmail — ketik kode 6 digit di bawah.", loading = false)
                            currentStep = 1
                            renderStep()
                            startStagePolling()
                            return@evaluateJavascript
                        }
                    } catch (_: Throwable) {}
                    if (tries < 10) {
                        handler.postDelayed(this, 1400L)
                    } else {
                        // Show OTP step anyway + suggest peeking webview if CAPTCHA appeared
                        updateStatus("Jika CAPTCHA muncul, ketuk 'Lihat Web' di kanan atas.", loading = false)
                        currentStep = 1
                        renderStep()
                        startStagePolling()
                    }
                }
            }
        }
        handler.postDelayed(emailInjector, 2200L)
    }

    private fun startStagePolling() {
        probeRunning = true
        handler.removeCallbacks(stageProbeRunnable)
        handler.postDelayed(stageProbeRunnable, 1500L)
    }

    private fun buildStep1Otp(col: LinearLayout) {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }
        card.addView(TextView(this).apply { text = "Verifikasi Kode OTP"; textSize = 16.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        card.addView(TextView(this).apply { text = "Masukkan 6 digit kode verifikasi yang dikirim ke $targetEmail."; textSize = 12.5f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, (12 * d).toInt()) })

        val otpEt = EditText(this).apply {
            hint = "000000"
            inputType = InputType.TYPE_CLASS_NUMBER
            textSize = 22f
            letterSpacing = 0.28f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            setHintTextColor(c.textSecondary)
            background = ThemeEngine.pillDrawable(c.cardBg, c.accent, 16f, d)
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
        }
        card.addView(otpEt)
        col.addView(card)

        col.addView(UiKit.pillButton(this, "Verifikasi OTP", MiuseIcon.CHECK, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 50, textSizeSp = 14.5f) {
            val code = otpEt.text.toString().trim()
            if (code.length < 4) {
                Toast.makeText(this, "Masukkan kode OTP minimal 4 digit.", Toast.LENGTH_SHORT).show()
                return@pillButton
            }
            updateStatus("Memverifikasi kode OTP...", loading = true)
            hiddenWebView.evaluateJavascript(AutoApproveJsEngine.buildSubmitOtpScript(code), null)
            startStagePolling()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (8 * d).toInt() } })

        val subRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        subRow.addView(UiKit.pillButton(this, "Lengkapi Profil", MiuseIcon.PERSON, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 42, textSizeSp = 12f) {
            currentStep = 2
            renderStep()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() } })
        subRow.addView(UiKit.pillButton(this, "Simpan & Buka", MiuseIcon.PLAY, c.cardBg, c.cardStroke, c.accent, heightDp = 42, textSizeSp = 12f) {
            finishOnboardingAndOpen()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        col.addView(subRow)
    }

    private fun buildStep2Profile(col: LinearLayout) {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }
        card.addView(TextView(this).apply { text = "Lengkapi Profil Akun Baru"; textSize = 16.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        card.addView(TextView(this).apply { text = "Diisi otomatis ke formulir pendaftaran lalu lanjut ke tahap Preparing VM."; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, (12 * d).toInt()) })

        fun styledEdit(hintTxt: String, initial: String = "") = EditText(this).apply {
            hint = hintTxt; setText(initial)
            setTextColor(c.textPrimary); setHintTextColor(c.textSecondary); textSize = 14f
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
            setPadding((13 * d).toInt(), (10 * d).toInt(), (13 * d).toInt(), (10 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
        }
        val firstEt = styledEdit("Nama Depan", targetName.ifBlank { "Miuse" })
        val lastEt = styledEdit("Nama Belakang", "User")
        val dobEt = styledEdit("Tanggal Lahir (DD-MM-YYYY)", "15-05-2000")
        card.addView(firstEt)
        card.addView(lastEt)
        card.addView(dobEt)
        col.addView(card)

        col.addView(UiKit.pillButton(this, "Kirim Profil & Siapkan VM", MiuseIcon.BOLT, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 50, textSizeSp = 14.5f) {
            updateStatus("Mengirim profil & menunggu Preparing VM...", loading = true)
            hiddenWebView.evaluateJavascript(
                AutoApproveJsEngine.buildFillProfileScript(firstEt.text.toString().trim(), lastEt.text.toString().trim(), dobEt.text.toString().trim()),
                null
            )
            currentStep = 3
            renderStep()
            startStagePolling()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
    }

    private fun buildStep3PreparingVm(col: LinearLayout) {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = ThemeEngine.glassCard(c, 24f, d)
            setPadding((20 * d).toInt(), (26 * d).toInt(), (20 * d).toInt(), (24 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        card.addView(ProgressBar(this).apply { layoutParams = LinearLayout.LayoutParams((48 * d).toInt(), (48 * d).toInt()).apply { gravity = Gravity.CENTER_HORIZONTAL } })
        card.addView(TextView(this).apply {
            text = "Menyiapkan Ruang VM..."
            textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); gravity = Gravity.CENTER
            setPadding(0, (14 * d).toInt(), 0, (4 * d).toInt())
        })
        card.addView(TextView(this).apply {
            text = if (detectedVmId.isNotBlank()) "VM ID terdeteksi: $detectedVmId" else "Otomatis menekan Continue & menangkap VM ID + cookie login."
            textSize = 12.5f; setTextColor(c.textSecondary); gravity = Gravity.CENTER
        })
        col.addView(card)

        col.addView(UiKit.pillButton(this, "Selesai & Masuk Chat Sekarang", MiuseIcon.PLAY, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 48, textSizeSp = 14f) {
            finishOnboardingAndOpen()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
    }

    private fun finishOnboardingAndOpen() {
        if (completed) return
        completed = true
        probeRunning = false
        handler.removeCallbacksAndMessages(null)

        val curUrl = if (::hiddenWebView.isInitialized) (hiddenWebView.url ?: "https://muse.ai") else "https://muse.ai"
        val cookies = try { CookieManager.getInstance().getCookie(curUrl).orEmpty() } catch (_: Throwable) { "" }
        val created = AppStore.addNewSlot(
            context = this,
            customName = targetName.ifBlank { targetEmail.substringBefore("@").ifBlank { "" } },
            customUrl = AppStore.getSettings(this).defaultUrl,
            email = targetEmail,
            cardColorHex = selectedColorHex,
            accountTag = selectedTag,
            vmId = detectedVmId,
            initialCookies = cookies
        )
        SlotLauncher.notifySlotUpdated(this, created.slotId)
        Toast.makeText(this, "✓ ${created.name} berhasil ditambahkan!", Toast.LENGTH_SHORT).show()
        SlotLauncher.openSlot(this, created.slotId)
        finish()
    }

    override fun onDestroy() {
        probeRunning = false
        handler.removeCallbacksAndMessages(null)
        try { if (::hiddenWebView.isInitialized) hiddenWebView.destroy() } catch (_: Throwable) {}
        super.onDestroy()
    }
}
