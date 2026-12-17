package com.miiuuu.miuse.ui.tabs

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MotionKit
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine

class AnnouncementActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (44 * d).toInt(), (18 * d).toInt(), (24 * d).toInt())
        }
        ViewCompat.setOnApplyWindowInsetsListener(col) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding((18 * d).toInt(), sys.top + (16 * d).toInt(), (18 * d).toInt(), sys.bottom + (24 * d).toInt())
            insets
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, (16 * d).toInt()) }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (14 * d).toInt()
        })
        header.addView(TextView(this).apply { text = "PEMBERITAHUAN"; textSize = 18f; letterSpacing = 0.12f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        col.addView(header)

        val items = listOf(
            "Miuse v5.1.0 — Kapasitas Unlimited & Registrasi OTP Native" to "Tambah akun tanpa batas (∞ Unlimited) via form OTP native + Auto-VM + 16 warna kartu, cek kuota 2x ketuk di tempat, header chat native (Monitor, Save Meta, VM ID, switch Auto-approve), pencarian/filter/urutkan, serta sensor privasi nama & email.",
            "Token Realtime & Visual Auto-Approve" to "Sisa kuota mingguan langsung tersadap saat login dengan badge persen di tombol melayang 'm', dan Auto Approve menampilkan kilatan hijau + banner HUD setiap kali menyetujui izin otomatis.",
            "100% Lokal & Bebas Bug" to "Arsitektur modular bersih dengan kunci tanda tangan permanen sehingga update APK langsung menimpa tanpa uninstall."
        )
        items.forEach { (title, body) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ThemeEngine.glassCard(c, 22f, d)
                setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
            }
            card.addView(TextView(this).apply { text = title; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
            card.addView(TextView(this).apply { text = body; textSize = 13f; setTextColor(c.textSecondary); setPadding(0, (5 * d).toInt(), 0, 0) })
            col.addView(card)
        }
        MotionKit.staggerChildren(col, stepDelayMs = 45L)
        root.addView(col)
        setContentView(root)
    }
}
