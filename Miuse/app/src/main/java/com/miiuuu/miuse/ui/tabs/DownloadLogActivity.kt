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
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import java.text.SimpleDateFormat
import java.util.*

class DownloadLogActivity : AppCompatActivity() {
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
        header.addView(TextView(this).apply { text = "LOG UNDUHAN"; textSize = 18f; letterSpacing = 0.12f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        col.addView(header)

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val logs = AppStore.getDownloadLogs(this)
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        if (logs.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Belum ada riwayat unduhan dari akun manapun."
                textSize = 14f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setTextColor(c.textSecondary)
                setPadding(0, (48 * d).toInt(), 0, 0)
            })
        } else {
            logs.forEach { entry ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = ThemeEngine.glassCard(c, 18f, d)
                    setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
                }
                card.addView(TextView(this).apply { text = entry.fileName; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
                card.addView(TextView(this).apply {
                    text = "${entry.slotName} · ${fmt.format(Date(entry.timestamp))} · ${entry.status}" +
                        if (entry.reason.isNotBlank()) "\nSebab: ${entry.reason}" else ""
                    textSize = 12f
                    setTextColor(if (entry.status == "FAILED") Color.parseColor("#DC2626") else Color.parseColor("#0D9488"))
                })
                list.addView(card)
            }
        }
        scroll.addView(list)
        col.addView(scroll)
        root.addView(col)
        setContentView(root)
    }
}
