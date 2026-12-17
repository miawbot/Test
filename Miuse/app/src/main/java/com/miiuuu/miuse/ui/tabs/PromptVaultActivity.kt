package com.miiuuu.miuse.ui.tabs

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.data.PromptTemplate
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import java.util.*

class PromptVaultActivity : AppCompatActivity() {

    private var activeCategory = "Semua"
    private var searchQuery = ""
    private lateinit var catRow: LinearLayout
    private lateinit var listCol: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        renderCategories()
        renderList()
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
            v.setPadding((18 * d).toInt(), sys.top + (16 * d).toInt(), (18 * d).toInt(), sys.bottom + (20 * d).toInt())
            insets
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, (14 * d).toInt()) }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (14 * d).toInt()
        })
        val tCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        tCol.addView(TextView(this).apply { text = "PUSTAKA PROMPT"; textSize = 18f; letterSpacing = 0.12f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        tCol.addView(TextView(this).apply { text = "TEMPLATE CEPAT UNTUK CHAT, TIM, BROADCAST & AGENT"; textSize = 10f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#0D9488")) })
        header.addView(tCol)
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.PLUS, 40) { showEditPromptDialog(null) })
        col.addView(header)

        col.addView(EditText(this).apply {
            hint = "Cari template prompt..."
            setHintTextColor(c.textSecondary)
            setTextColor(c.textPrimary)
            textSize = 14f
            background = ThemeEngine.pillDrawable(c.cardBg, c.cardStroke, 18f, d)
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    searchQuery = s?.toString()?.trim().orEmpty()
                    renderList()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        })

        val catScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (12 * d).toInt() }
        }
        catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        catScroll.addView(catRow)
        col.addView(catScroll)

        val scroll = ScrollView(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
        listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listCol)
        col.addView(scroll)

        root.addView(col)
        setContentView(root)
    }

    private fun renderCategories() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        catRow.removeAllViews()
        listOf("Semua", "Tim", "Browser", "Konten", "Tugas", "Umum").forEach { cat ->
            val picked = cat == activeCategory
            catRow.addView(TextView(this).apply {
                text = cat
                textSize = 12f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (picked) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (picked) c.primaryPill else c.cardBg, c.cardStroke, 16f, d)
                setPadding((13 * d).toInt(), (7 * d).toInt(), (13 * d).toInt(), (7 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    activeCategory = cat
                    renderCategories()
                    renderList()
                }
            })
        }
    }

    private fun renderList() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        listCol.removeAllViews()
        val items = AppStore.getPromptTemplates(this).filter { p ->
            (activeCategory == "Semua" || p.category.equals(activeCategory, ignoreCase = true)) &&
                (searchQuery.isBlank() || p.title.contains(searchQuery, true) || p.body.contains(searchQuery, true))
        }
        if (items.isEmpty()) {
            listCol.addView(TextView(this).apply {
                text = "Belum ada template yang cocok. Ketuk + di kanan atas untuk membuat prompt baru."
                textSize = 13f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setTextColor(c.textSecondary)
                setPadding(0, (36 * d).toInt(), 0, 0)
            })
            return
        }
        items.forEach { p ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((15 * d).toInt(), (13 * d).toInt(), (15 * d).toInt(), (13 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
            }
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            top.addView(TextView(this).apply {
                text = (if (p.isPinned) "★ " else "") + p.title
                textSize = 15f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.textPrimary)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            top.addView(TextView(this).apply {
                text = p.category
                textSize = 10.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.accent)
                background = ThemeEngine.pillDrawable(Color.parseColor("#206C4CE6"), Color.TRANSPARENT, 10f, d)
                setPadding((8 * d).toInt(), (3 * d).toInt(), (8 * d).toInt(), (3 * d).toInt())
            })
            card.addView(top)

            card.addView(TextView(this).apply {
                text = p.body
                textSize = 12.5f
                setTextColor(c.textSecondary)
                setPadding(0, (6 * d).toInt(), 0, (10 * d).toInt())
            })

            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            fun chip(lbl: String, fill: Int, fg: Int, onClick: () -> Unit) = TextView(this).apply {
                text = lbl; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(fg); gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(fill, c.cardStroke, 12f, d)
                setPadding((11 * d).toInt(), (5 * d).toInt(), (11 * d).toInt(), (5 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener { onClick() }
            }
            row.addView(chip("Salin", c.primaryPill, c.primaryPillText) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText(p.title, p.body))
                Toast.makeText(this, "Prompt disalin!", Toast.LENGTH_SHORT).show()
            })
            row.addView(chip(if (p.isPinned) "Lepas Pin" else "Pin", c.cardBg, c.textPrimary) {
                AppStore.upsertPromptTemplate(this, p.copy(isPinned = !p.isPinned))
                renderList()
            })
            row.addView(chip("Edit", c.cardBg, c.textPrimary) { showEditPromptDialog(p) })
            row.addView(android.view.View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            row.addView(chip("Hapus", Color.parseColor("#18DC2626"), Color.parseColor("#DC2626")) {
                AppStore.deletePromptTemplate(this, p.id)
                renderList()
            })
            card.addView(row)
            listCol.addView(card)
        }
    }

    private fun showEditPromptDialog(existing: PromptTemplate?) {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * d).toInt(), (12 * d).toInt(), (20 * d).toInt(), (6 * d).toInt()) }
        val titleEt = EditText(this).apply { hint = "Judul prompt"; setText(existing?.title ?: "") }
        val cats = listOf("Tim", "Browser", "Konten", "Tugas", "Umum")
        val catSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@PromptVaultActivity, android.R.layout.simple_spinner_dropdown_item, cats)
            setSelection(cats.indexOf(existing?.category ?: "Umum").coerceAtLeast(0))
        }
        val bodyEt = EditText(this).apply { hint = "Tulis isi template prompt..."; minLines = 3; setText(existing?.body ?: "") }
        box.addView(titleEt)
        box.addView(catSpinner)
        box.addView(bodyEt)
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Prompt Baru" else "Edit Prompt")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                val t = titleEt.text.toString().trim()
                val b = bodyEt.text.toString().trim()
                if (t.isNotBlank() && b.isNotBlank()) {
                    AppStore.upsertPromptTemplate(
                        this,
                        PromptTemplate(
                            id = existing?.id ?: UUID.randomUUID().toString(),
                            title = t,
                            category = cats[catSpinner.selectedItemPosition],
                            body = b,
                            isPinned = existing?.isPinned ?: false,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    renderList()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
