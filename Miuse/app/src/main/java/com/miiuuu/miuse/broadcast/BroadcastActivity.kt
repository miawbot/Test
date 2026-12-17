package com.miiuuu.miuse.broadcast

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine

class BroadcastActivity : AppCompatActivity() {

    private val selectedSlots = mutableSetOf<Int>()
    private lateinit var inputMsg: EditText
    private lateinit var countLabel: TextView
    private lateinit var slotListContainer: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private val statusPoller = object : Runnable {
        override fun run() {
            renderSlotList()
            handler.postDelayed(this, 1200L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppStore.resetBroadcastStatuses(this)
        buildUi()
        handler.postDelayed(statusPoller, 1200L)
    }

    private fun buildUi() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (44 * d).toInt(), (18 * d).toInt(), (24 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(col) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding((18 * d).toInt(), sys.top + (16 * d).toInt(), (18 * d).toInt(), sys.bottom + (16 * d).toInt())
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, (18 * d).toInt())
        }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (14 * d).toInt()
        })
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleCol.addView(TextView(this).apply { text = "BROADCAST"; textSize = 20f; letterSpacing = 0.14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        titleCol.addView(TextView(this).apply { text = "SATU PESAN KE BANYAK AKUN"; textSize = 11f; letterSpacing = 0.12f; setTextColor(c.textSecondary) })
        header.addView(titleCol)
        col.addView(header)

        inputMsg = EditText(this).apply {
            hint = "Tulis pesan broadcast..."
            setHintTextColor(c.textSecondary)
            setTextColor(c.textPrimary)
            textSize = 15f
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 20f, d)
            setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (12 * d).toInt()
            }
        }
        col.addView(inputMsg)

        val chipRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = (20 * d).toInt()
            }
        }
        listOf("Pustaka Prompt", "Cek Miuse Talk", "Lapor Progres").forEachIndexed { idx, preset ->
            chipRow.addView(TextView(this).apply {
                text = preset
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textPrimary)
                gravity = Gravity.CENTER
                maxLines = 1
                background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 20f, d)
                setPadding((8 * d).toInt(), (10 * d).toInt(), (8 * d).toInt(), (10 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx < 2) marginEnd = (8 * d).toInt()
                }
                setOnClickListener {
                    if (preset == "Pustaka Prompt") {
                        val prompts = AppStore.getPromptTemplates(this@BroadcastActivity)
                        if (prompts.isEmpty()) {
                            Toast.makeText(this@BroadcastActivity, "Pustaka Prompt kosong.", Toast.LENGTH_SHORT).show()
                        } else {
                            android.app.AlertDialog.Builder(this@BroadcastActivity)
                                .setTitle("Pilih dari Pustaka Prompt")
                                .setItems(prompts.map { "${it.title} (${it.category})" }.toTypedArray()) { _, which ->
                                    inputMsg.setText(prompts[which].body)
                                }
                                .show()
                        }
                    } else {
                        inputMsg.setText(preset)
                    }
                }
            })
        }
        col.addView(chipRow)

        val selHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, (12 * d).toInt())
        }
        selHeader.addView(TextView(this).apply {
            text = "Pilih akun tujuan"
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        countLabel = TextView(this).apply {
            text = "0 dipilih"
            textSize = 13f
            setTextColor(c.textSecondary)
            setPadding(0, 0, (10 * d).toInt(), 0)
        }
        selHeader.addView(countLabel)
        selHeader.addView(MiuseSwitch(this, false, c.accent, Color.parseColor("#886A6288")) { checked ->
            selectedSlots.clear()
            if (checked) {
                val st = AppStore.getSettings(this@BroadcastActivity)
                val eligible = AppStore.selectHealthySlots(this@BroadcastActivity, AppStore.getSlots(this@BroadcastActivity))
                eligible.forEach { selectedSlots.add(it.slotId) }
                if (st.smartTokenRotationEnabled && eligible.size < AppStore.getSlots(this@BroadcastActivity).size) {
                    Toast.makeText(this@BroadcastActivity, "Smart Rotation: akun token tipis dilewati otomatis.", Toast.LENGTH_SHORT).show()
                }
            }
            renderSlotList()
        })
        col.addView(selHeader)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        slotListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(slotListContainer)
        col.addView(scroll)

        col.addView(
            UiKit.pillButton(this, "Kirim", null, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 50, textSizeSp = 15.5f) {
                startBroadcast(wakeOnly = false)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (12 * d).toInt()
                    bottomMargin = (10 * d).toInt()
                }
            }
        )

        col.addView(
            UiKit.pillButton(this, "Bangunkan Semua", MiuseIcon.ARROW_UP, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 48, textSizeSp = 14.5f) {
                startBroadcast(wakeOnly = true)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (10 * d).toInt()
                }
            }
        )

        col.addView(TextView(this).apply {
            text = "Pesan dikirim sebagai chat baru di tiap akun, satu per satu"
            textSize = 12f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setTextColor(c.textSecondary)
        })

        root.addView(col)
        setContentView(root)
        renderSlotList()
    }

    private fun renderSlotList() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val slots = AppStore.getSlots(this)
        countLabel.text = "${selectedSlots.size} dipilih"
        slotListContainer.removeAllViews()

        if (slots.isEmpty()) {
            slotListContainer.addView(TextView(this).apply {
                text = "Belum ada akun. Tambahkan akun dulu dari halaman utama."
                textSize = 13f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setTextColor(c.textSecondary)
                setPadding(0, (32 * d).toInt(), 0, 0)
            })
            return
        }

        slots.forEach { slot ->
            val st = AppStore.getBroadcastStatus(this, slot.slotId)
            val checked = slot.slotId in selectedSlots

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (10 * d).toInt()
                }
                isClickable = true
                setOnClickListener {
                    if (checked) selectedSlots.remove(slot.slotId) else selectedSlots.add(slot.slotId)
                    renderSlotList()
                }
            }

            row.addView(TextView(this).apply {
                text = slot.name.take(1).uppercase()
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.accent)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(Color.TRANSPARENT, c.accent, 20f, d)
                layoutParams = LinearLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt()).apply { marginEnd = (12 * d).toInt() }
            })

            val mid = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            mid.addView(TextView(this).apply { text = slot.name; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
            val (statusTxt, statusCol) = when (st.state) {
                "SENDING" -> (st.detail.ifBlank { "Mengirim..." }) to c.accent
                "SENT" -> "✓ ${st.detail.ifBlank { "Terkirim" }}" to Color.parseColor("#0D9488")
                "FAILED" -> "✕ ${st.detail.ifBlank { "Gagal" }}" to Color.parseColor("#DC2626")
                else -> "Siap kirim" to Color.parseColor("#0D9488")
            }
            mid.addView(TextView(this).apply { text = statusTxt; textSize = 12f; setTextColor(statusCol) })
            row.addView(mid)

            row.addView(CheckBox(this).apply { isChecked = checked; isClickable = false })
            slotListContainer.addView(row)
        }
    }

    private fun startBroadcast(wakeOnly: Boolean) {
        val slots = AppStore.getSlots(this)
        val targets = if (wakeOnly) slots.map { it.slotId } else selectedSlots.toList()
        if (targets.isEmpty()) {
            Toast.makeText(this, "Pilih minimal 1 akun dulu.", Toast.LENGTH_SHORT).show()
            return
        }
        val msg = inputMsg.text.toString().trim()
        if (!wakeOnly && msg.isBlank()) {
            Toast.makeText(this, "Tulis pesan broadcast dulu.", Toast.LENGTH_SHORT).show()
            return
        }
        val i = Intent(this, BroadcastService::class.java).apply {
            putExtra("message", msg)
            putExtra("slot_ids", targets.toIntArray())
            putExtra("wake_only", wakeOnly)
        }
        ContextCompat.startForegroundService(this, i)
        Toast.makeText(this, if (wakeOnly) "Membangunkan ${targets.size} akun..." else "Mengirim broadcast ke ${targets.size} akun...", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        handler.removeCallbacks(statusPoller)
        super.onDestroy()
    }
}
