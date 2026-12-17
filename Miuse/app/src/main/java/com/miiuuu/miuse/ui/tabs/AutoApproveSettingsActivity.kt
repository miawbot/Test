package com.miiuuu.miuse.ui.tabs

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.data.AutoApproveLog
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import java.text.SimpleDateFormat
import java.util.*

class AutoApproveSettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderUi()
    }

    private fun renderUi() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val s = AppStore.getSettings(this)
        val logs = AppStore.getAutoApproveLogs(this)

        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (44 * d).toInt(), (18 * d).toInt(), (32 * d).toInt())
        }
        ViewCompat.setOnApplyWindowInsetsListener(col) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding((18 * d).toInt(), sys.top + (16 * d).toInt(), (18 * d).toInt(), sys.bottom + (24 * d).toInt())
            insets
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, (16 * d).toInt()) }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (14 * d).toInt()
        })
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        titleCol.addView(TextView(this).apply { text = "MODE AUTO APPROVE"; textSize = 18f; letterSpacing = 0.1f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        titleCol.addView(TextView(this).apply {
            text = if (s.autoApproveMaster) "AKTIF · ${logs.size} TINDAKAN TERCATAT" else "NONAKTIF"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (s.autoApproveMaster) Color.parseColor("#0D9488") else Color.parseColor("#DC2626"))
        })
        header.addView(titleCol)
        col.addView(header)

        fun addToggleCard(title: String, desc: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
            }
            val left = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (12 * d).toInt() }
            }
            left.addView(TextView(this).apply { text = title; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
            left.addView(TextView(this).apply { text = desc; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (3 * d).toInt(), 0, 0) })
            card.addView(left)
            card.addView(MiuseSwitch(this, checked, c.accent, Color.parseColor("#886A6288"), onChanged))
            col.addView(card)
        }

        addToggleCard("Aktifkan Auto Approve Master", "Menyetujui semua kartu izin otomatis (DOM & Shadow DOM) tanpa perlu klik manual.", s.autoApproveMaster) { on ->
            AppStore.saveSettings(this, AppStore.getSettings(this).copy(autoApproveMaster = on))
            renderUi()
        }
        addToggleCard("Notifikasi Visual & Sorot Hijau di Layar", "Menampilkan banner '✓ Auto Approve' & kilatan hijau pada tombol saat diklik otomatis agar kerjanya terlihat jelas.", s.autoApproveVisualHud) { on ->
            AppStore.saveSettings(this, AppStore.getSettings(this).copy(autoApproveVisualHud = on))
        }
        addToggleCard("Full Auto Bypass (Nol Konfirmasi)", "Otomatis klik tombol Setuju, Izinkan Sekali/Selalu, Allow, Confirm, Continue, dan Run di kartu dialog.", s.autoApproveFullBypass) { on ->
            AppStore.saveSettings(this, AppStore.getSettings(this).copy(autoApproveFullBypass = on))
        }
        addToggleCard("Pagar Keamanan Pembayaran & OTP", "Jika aktif, Auto Approve tidak akan mengklik dialog yang mengandung kata pembayaran/OTP/password.", s.hardFencePaymentOtp) { on ->
            AppStore.saveSettings(this, AppStore.getSettings(this).copy(hardFencePaymentOtp = on))
        }

        // Custom Keywords Card
        val kwCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 20f, d)
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }
        kwCard.addView(TextView(this).apply { text = "Kata Kunci Tombol Kustom (Opsional)"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        kwCard.addView(TextView(this).apply {
            text = "Pisahkan dengan koma agar Auto Approve juga otomatis mengklik tombol tambahan (misal: Klaim, Ambil Tugas, Verifikasi)."
            textSize = 12f
            setTextColor(c.textSecondary)
            setPadding(0, (3 * d).toInt(), 0, (8 * d).toInt())
        })
        val kwEt = EditText(this).apply {
            hint = "Contoh: Klaim, Ambil, Lanjutkan"
            setText(s.autoApproveCustomKeywords)
            setTextColor(c.textPrimary)
            setHintTextColor(c.textSecondary)
            textSize = 13.5f
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 14f, d)
            setPadding((12 * d).toInt(), (9 * d).toInt(), (12 * d).toInt(), (9 * d).toInt())
        }
        kwCard.addView(kwEt)
        kwCard.addView(
            UiKit.pillButton(this, "Simpan Kata Kunci Kustom", MiuseIcon.CHECK, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 42, textSizeSp = 13f) {
                AppStore.saveSettings(this, AppStore.getSettings(this).copy(autoApproveCustomKeywords = kwEt.text.toString().trim()))
                Toast.makeText(this, "Kata kunci Auto Approve disimpan!", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (10 * d).toInt() } }
        )
        col.addView(kwCard)

        val slots = AppStore.getSlots(this)
        if (slots.isNotEmpty()) {
            col.addView(TextView(this).apply { text = "AUTO APPROVE PER SLOT"; textSize = 11f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.1f; setTextColor(c.textSecondary); setPadding((4 * d).toInt(), (4 * d).toInt(), 0, (8 * d).toInt()) })
            slots.forEach { slot ->
                addToggleCard(
                    slot.name,
                    "Auto-approve ${if (slot.autoApproveEnabled) "aktif" else "jeda"} · Total ${slot.autoApproveCount}x disetujui",
                    slot.autoApproveEnabled
                ) { on ->
                    AppStore.updateSlot(this, slot.slotId) { it.copy(autoApproveEnabled = on) }
                }
            }
        }

        // Live Log Card with Test & Clear actions
        val logCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 20f, d)
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (8 * d).toInt() }
        }
        val logHdr = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, (8 * d).toInt()) }
        logHdr.addView(TextView(this).apply { text = "Riwayat Auto Approve (${logs.size})"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        logHdr.addView(TextView(this).apply {
            text = "Uji Simulasi"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0D9488"))
            gravity = Gravity.CENTER
            background = ThemeEngine.pillDrawable(c.badgeGreenBg, Color.TRANSPARENT, 12f, d)
            setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
            setOnClickListener {
                val firstSlot = AppStore.getSlots(this@AutoApproveSettingsActivity).firstOrNull()
                AppStore.addAutoApproveLog(
                    this@AutoApproveSettingsActivity,
                    AutoApproveLog(firstSlot?.slotId ?: 1, firstSlot?.name ?: "Simulasi", "Izinkan (Uji Coba)")
                )
                Toast.makeText(this@AutoApproveSettingsActivity, "✓ Auto Approve berfungsi! Log berhasil dicatat.", Toast.LENGTH_SHORT).show()
                renderUi()
            }
        })
        if (logs.isNotEmpty()) {
            logHdr.addView(TextView(this).apply {
                text = "Hapus"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor("#DC2626"))
                setPadding((6 * d).toInt(), (5 * d).toInt(), (4 * d).toInt(), (5 * d).toInt())
                setOnClickListener {
                    AppStore.clearAutoApproveLogs(this@AutoApproveSettingsActivity)
                    renderUi()
                }
            })
        }
        logCard.addView(logHdr)

        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        if (logs.isEmpty()) {
            logCard.addView(TextView(this).apply {
                text = "Belum ada kartu izin yang muncul. Begitu muncul tombol izin/setuju di dalam akun, tombol akan berkilat hijau, diklik otomatis, dan muncul banner konfirmasi di atas layar."
                textSize = 12f
                setTextColor(c.textSecondary)
            })
        } else {
            logs.take(30).forEach { log ->
                logCard.addView(TextView(this).apply {
                    text = "✓ [${fmt.format(Date(log.timestamp))}] ${log.slotName} → klik \"${log.labelClicked}\""
                    textSize = 12f
                    setTextColor(Color.parseColor("#0D9488"))
                    setPadding(0, (3 * d).toInt(), 0, (3 * d).toInt())
                })
            }
        }
        col.addView(logCard)

        scroll.addView(col)
        root.addView(scroll)
        setContentView(root)
    }
}
