package com.miiuuu.miuse.ui.tabs

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.data.MiuseTalkMessage
import com.miiuuu.miuse.data.ScheduledTask
import com.miiuuu.miuse.service.KeepAliveService
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import java.text.SimpleDateFormat
import java.util.*

class AutomationActivity : AppCompatActivity() {

    private lateinit var contentCol: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildShell()
        renderContent()
    }

    override fun onResume() {
        super.onResume()
        renderContent()
    }

    private fun buildShell() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (44 * d).toInt(), (18 * d).toInt(), (24 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(outer) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding((18 * d).toInt(), sys.top + (16 * d).toInt(), (18 * d).toInt(), sys.bottom + (20 * d).toInt())
            insets
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, (16 * d).toInt())
        }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (14 * d).toInt()
        })
        val tCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        tCol.addView(TextView(this).apply { text = "OTOMASI & JADWAL"; textSize = 18f; letterSpacing = 0.12f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        tCol.addView(TextView(this).apply { text = "CRON LOKAL · AUTO-WARMUP · SMART ROTATION"; textSize = 10f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#0D9488")) })
        header.addView(tCol)
        outer.addView(header)

        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(contentCol)
        outer.addView(scroll)

        root.addView(outer)
        setContentView(root)
    }

    private fun renderContent() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val s = AppStore.getSettings(this)
        val slots = AppStore.syncLiveWarmStates(this)
        contentCol.removeAllViews()

        // 1. AUTO-WARMUP BERKALA CARD
        val warmCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val wTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val wLeft = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (12 * d).toInt() } }
        wLeft.addView(TextView(this).apply { text = "Auto-Warmup Berkala"; textSize = 15.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        wLeft.addView(TextView(this).apply { text = "Ping senyap otomatis ke semua akun hangat agar server Muse tidak tidur dan menghindari status 'sedang pemanasan'."; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, 0) })
        wTop.addView(wLeft)
        wTop.addView(MiuseSwitch(this, s.autoWarmupEnabled, c.accent, Color.parseColor("#886A6288")) { on ->
            AppStore.saveSettings(this, AppStore.getSettings(this).copy(autoWarmupEnabled = on))
            if (on) {
                try { ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java)) } catch (_: Throwable) {}
            }
            Toast.makeText(this, if (on) "Auto-Warmup aktif!" else "Auto-Warmup dimatikan", Toast.LENGTH_SHORT).show()
            renderContent()
        })
        warmCard.addView(wTop)

        val wIntRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (12 * d).toInt(), 0, (10 * d).toInt()) }
        wIntRow.addView(TextView(this).apply { text = "Interval ping:"; textSize = 12f; setTextColor(c.textSecondary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        listOf(5, 10, 15, 30).forEach { mins ->
            val picked = s.autoWarmupIntervalMin == mins
            wIntRow.addView(TextView(this).apply {
                text = "${mins}m"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (picked) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (picked) c.primaryPill else c.cardBg, c.cardStroke, 12f, d)
                setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
                setOnClickListener {
                    AppStore.saveSettings(this@AutomationActivity, AppStore.getSettings(this@AutomationActivity).copy(autoWarmupIntervalMin = mins))
                    renderContent()
                }
            })
        }
        warmCard.addView(wIntRow)

        warmCard.addView(
            UiKit.pillButton(this, "Ping Warmup Semua Akun Hangat Sekarang", MiuseIcon.BOLT, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 42, textSizeSp = 12.5f) {
                SlotLauncher.sendWarmupPing(this, 0)
                Toast.makeText(this, "Ping pemanasan dikirim ke semua akun hangat!", Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
        )
        contentCol.addView(warmCard)

        // 2. SMART TOKEN ROTATION CARD
        val rotCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val rTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val rLeft = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (12 * d).toInt() } }
        rLeft.addView(TextView(this).apply { text = "Smart Token Rotation"; textSize = 15.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        rLeft.addView(TextView(this).apply { text = "Otomatis melewati akun yang sisa token mingguannya di bawah batas aman lalu mengalihkan tugas ke akun yang lebih lega."; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, 0) })
        rTop.addView(rLeft)
        rTop.addView(MiuseSwitch(this, s.smartTokenRotationEnabled, c.accent, Color.parseColor("#886A6288")) { on ->
            AppStore.saveSettings(this, AppStore.getSettings(this).copy(smartTokenRotationEnabled = on))
            renderContent()
        })
        rotCard.addView(rTop)

        val rThrRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (12 * d).toInt(), 0, (6 * d).toInt()) }
        rThrRow.addView(TextView(this).apply { text = "Batas minimum aman:"; textSize = 12f; setTextColor(c.textSecondary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        listOf(10, 15, 20, 25).forEach { pct ->
            val picked = s.tokenLowThresholdPercent == pct
            rThrRow.addView(TextView(this).apply {
                text = "<$pct%"
                textSize = 11.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(if (picked) c.primaryPillText else c.textPrimary)
                gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (picked) c.primaryPill else c.cardBg, c.cardStroke, 12f, d)
                setPadding((10 * d).toInt(), (5 * d).toInt(), (10 * d).toInt(), (5 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (6 * d).toInt() }
                setOnClickListener {
                    AppStore.saveSettings(this@AutomationActivity, AppStore.getSettings(this@AutomationActivity).copy(tokenLowThresholdPercent = pct))
                    renderContent()
                }
            })
        }
        rotCard.addView(rThrRow)

        val lowList = slots.filter { AppStore.isSlotLowToken(it, s) }
        val healthyCount = slots.size - lowList.size
        rotCard.addView(TextView(this).apply {
            text = if (slots.isEmpty()) "Belum ada akun." else "Status saat ini: $healthyCount akun aman · ${lowList.size} akun di bawah ${s.tokenLowThresholdPercent}%"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (lowList.isNotEmpty()) Color.parseColor("#D97706") else Color.parseColor("#0D9488"))
        })
        contentCol.addView(rotCard)

        // 3. PENJADWAL OTOMATIS (CRON LOKAL)
        contentCol.addView(
            UiKit.pillButton(this, "Buat Jadwal Otomatis Baru", MiuseIcon.CALENDAR, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 48, textSizeSp = 14f) {
                showScheduleEditorDialog(null)
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() } }
        )

        val tasks = AppStore.getScheduledTasks(this)
        contentCol.addView(TextView(this).apply {
            text = "DAFTAR JADWAL AKTIF (${tasks.count { it.enabled }}/${tasks.size})"
            textSize = 11f
            letterSpacing = 0.12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textSecondary)
            setPadding((4 * d).toInt(), 0, 0, (8 * d).toInt())
        })

        if (tasks.isEmpty()) {
            contentCol.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = ThemeEngine.glassCard(c, 20f, d)
                setPadding((18 * d).toInt(), (24 * d).toInt(), (18 * d).toInt(), (24 * d).toInt())
                addView(TextView(this@AutomationActivity).apply {
                    text = "Belum ada jadwal otomatis.\nBuat jadwal harian (misal jam 07:00) atau tiap beberapa menit untuk mengirim prompt, menjalankan Muse Browser Agent, atau memicu diskusi Miuse Talk secara otomatis."
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(c.textSecondary)
                })
            })
        } else {
            val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
            val slotMap = slots.associateBy { it.slotId }
            tasks.forEach { t ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = ThemeEngine.glassCard(c, 20f, d)
                    setPadding((15 * d).toInt(), (14 * d).toInt(), (15 * d).toInt(), (14 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
                }
                val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (10 * d).toInt() } }
                left.addView(TextView(this).apply { text = t.title; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
                val whenTxt = if (t.scheduleType == "INTERVAL_MIN") "Tiap ${t.intervalMinutes} menit" else "Harian jam %02d:%02d".format(t.hour, t.minute)
                val typeTxt = when (t.actionType) {
                    "BROWSER_AGENT" -> "Browser Agent"
                    "TEAM_TALK" -> "Miuse Talk Tim"
                    else -> "Prompt Chat"
                }
                val accTxt = if (t.targetSlotId == 0) "Auto-Pilih Akun Terbaik" else (slotMap[t.targetSlotId]?.name ?: "Akun ${t.targetSlotId}")
                left.addView(TextView(this).apply { text = "$whenTxt · $typeTxt · $accTxt"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.accent); setPadding(0, (3 * d).toInt(), 0, 0) })
                top.addView(left)
                top.addView(MiuseSwitch(this, t.enabled, c.accent, Color.parseColor("#886A6288")) { on ->
                    AppStore.upsertScheduledTask(this, t.copy(enabled = on))
                    renderContent()
                })
                card.addView(top)

                if (t.payload.isNotBlank()) {
                    card.addView(TextView(this).apply {
                        text = t.payload.take(120)
                        textSize = 12f
                        setTextColor(c.textSecondary)
                        setPadding(0, (6 * d).toInt(), 0, (4 * d).toInt())
                    })
                }
                if (t.lastRunTs > 0L) {
                    card.addView(TextView(this).apply {
                        text = "Terakhir jalan: ${fmt.format(Date(t.lastRunTs))} (${t.lastResult})"
                        textSize = 11f
                        setTextColor(Color.parseColor("#0D9488"))
                    })
                }

                val acts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, (10 * d).toInt(), 0, 0) }
                fun chip(lbl: String, fill: Int, fg: Int, onClick: () -> Unit) = TextView(this).apply {
                    text = lbl; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(fg); gravity = Gravity.CENTER
                    background = ThemeEngine.pillDrawable(fill, c.cardStroke, 12f, d)
                    setPadding((11 * d).toInt(), (5 * d).toInt(), (11 * d).toInt(), (5 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = (6 * d).toInt() }
                    setOnClickListener { onClick() }
                }
                acts.addView(chip("▶ Jalankan", c.badgeGreenBg, c.badgeGreenText) { runTaskImmediately(t) })
                acts.addView(chip("Edit", c.cardBg, c.textPrimary) { showScheduleEditorDialog(t) })
                acts.addView(android.view.View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
                acts.addView(chip("Hapus", Color.parseColor("#18DC2626"), Color.parseColor("#DC2626")) {
                    AppStore.deleteScheduledTask(this, t.id)
                    renderContent()
                })
                card.addView(acts)
                contentCol.addView(card)
            }
        }
    }

    private fun runTaskImmediately(task: ScheduledTask) {
        val bestSlot = AppStore.pickBestAvailableSlot(this, task.targetSlotId)
        if (bestSlot == null) {
            Toast.makeText(this, "Tambahkan minimal 1 akun dulu.", Toast.LENGTH_SHORT).show()
            return
        }
        val resTxt: String
        when (task.actionType) {
            "BROWSER_AGENT" -> {
                SlotLauncher.runAgentGoalOnSlot(this, bestSlot.slotId, task.browserUrl.ifBlank { "https://pr.social" }, task.payload.ifBlank { "Cek halaman ini." })
                resTxt = "Agent dijalankan di ${bestSlot.name}"
            }
            "TEAM_TALK" -> {
                val roomId = "general"
                val prompt = task.payload.ifBlank { "Lapor progres jadwal." }
                AppStore.addMiuseTalkMessage(this, MiuseTalkMessage(UUID.randomUUID().toString(), roomId, "Jadwal Otomatis", prompt))
                val reqId = "sched_${System.currentTimeMillis()}"
                if (bestSlot.isWarm) SlotLauncher.sendTalkPromptToWarmSlot(this, bestSlot.slotId, roomId, reqId, prompt)
                else SlotLauncher.openSlot(this, bestSlot.slotId, talkMessage = prompt, talkRoomId = roomId, talkReqId = reqId)
                SlotLauncher.notifyTalkUpdated(this, roomId)
                resTxt = "Dikirim ke Tim via ${bestSlot.name}"
            }
            else -> {
                val prompt = task.payload.ifBlank { "Cek status terbaru." }
                if (bestSlot.isWarm) {
                    val bIntent = Intent(SlotLauncher.ACTION_BROADCAST_SEND).apply {
                        setPackage(packageName)
                        putExtra(SlotLauncher.EXTRA_SLOT_ID, bestSlot.slotId)
                        putExtra(SlotLauncher.EXTRA_BROADCAST_MESSAGE, prompt)
                    }
                    sendBroadcast(bIntent)
                } else {
                    SlotLauncher.openSlot(this, bestSlot.slotId, broadcastMessage = prompt)
                }
                resTxt = "Prompt dikirim ke ${bestSlot.name}"
            }
        }
        AppStore.upsertScheduledTask(this, task.copy(lastRunTs = System.currentTimeMillis(), lastResult = resTxt))
        Toast.makeText(this, resTxt, Toast.LENGTH_SHORT).show()
        renderContent()
    }

    private fun showScheduleEditorDialog(existing: ScheduledTask?) {
        val d = resources.displayMetrics.density
        val scroll = ScrollView(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * d).toInt(), (14 * d).toInt(), (20 * d).toInt(), (6 * d).toInt()) }

        val titleEt = EditText(this).apply { hint = "Nama jadwal (mis. Cek Bounty Pagi)"; setText(existing?.title ?: "") }
        val actionTypes = listOf("CHAT_PROMPT" to "Kirim Prompt ke Akun", "BROWSER_AGENT" to "Jalankan Muse Browser Agent", "TEAM_TALK" to "Picu Diskusi Miuse Talk Tim")
        val actionSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@AutomationActivity, android.R.layout.simple_spinner_dropdown_item, actionTypes.map { it.second })
            setSelection(actionTypes.indexOfFirst { it.first == existing?.actionType }.coerceAtLeast(0))
        }

        val slots = AppStore.getSlots(this)
        val slotChoices = listOf(0 to "Auto-Pilih Akun Terbaik (Smart Rotation)") + slots.map { it.slotId to it.name }
        val slotSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@AutomationActivity, android.R.layout.simple_spinner_dropdown_item, slotChoices.map { it.second })
            setSelection(slotChoices.indexOfFirst { it.first == existing?.targetSlotId }.coerceAtLeast(0))
        }

        val schedTypes = listOf("DAILY_TIME" to "Harian pada Jam Tertentu", "INTERVAL_MIN" to "Berulang Setiap N Menit")
        val schedSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@AutomationActivity, android.R.layout.simple_spinner_dropdown_item, schedTypes.map { it.second })
            setSelection(schedTypes.indexOfFirst { it.first == existing?.scheduleType }.coerceAtLeast(0))
        }

        val timeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val hourEt = EditText(this).apply { hint = "Jam (0-23)"; inputType = InputType.TYPE_CLASS_NUMBER; setText((existing?.hour ?: 7).toString()); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        val minEt = EditText(this).apply { hint = "Menit (0-59)"; inputType = InputType.TYPE_CLASS_NUMBER; setText((existing?.minute ?: 0).toString()); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        val intEt = EditText(this).apply { hint = "Interval (menit)"; inputType = InputType.TYPE_CLASS_NUMBER; setText((existing?.intervalMinutes ?: 60).toString()); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
        timeRow.addView(hourEt); timeRow.addView(minEt); timeRow.addView(intEt)

        val urlEt = EditText(this).apply { hint = "URL Browser (khusus Browser Agent)"; setText(existing?.browserUrl ?: "https://pr.social") }
        val payloadEt = EditText(this).apply { hint = "Isi prompt / target tugas..."; setText(existing?.payload ?: "") }

        box.addView(titleEt)
        box.addView(TextView(this).apply { text = "Jenis Aksi:"; textSize = 12f; setTypeface(null, Typeface.BOLD); setPadding(0, (8 * d).toInt(), 0, 0) })
        box.addView(actionSpinner)
        box.addView(TextView(this).apply { text = "Akun Target:"; textSize = 12f; setTypeface(null, Typeface.BOLD); setPadding(0, (8 * d).toInt(), 0, 0) })
        box.addView(slotSpinner)
        box.addView(TextView(this).apply { text = "Tipe Jadwal:"; textSize = 12f; setTypeface(null, Typeface.BOLD); setPadding(0, (8 * d).toInt(), 0, 0) })
        box.addView(schedSpinner)
        box.addView(TextView(this).apply { text = "Jam | Menit | Interval (menit):"; textSize = 11.5f; setPadding(0, (6 * d).toInt(), 0, 0) })
        box.addView(timeRow)
        box.addView(urlEt)
        box.addView(payloadEt)
        scroll.addView(box)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Jadwal Otomatis Baru" else "Edit Jadwal")
            .setView(scroll)
            .setPositiveButton("Simpan") { _, _ ->
                val task = ScheduledTask(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    title = titleEt.text.toString().trim().ifBlank { "Jadwal Otomatis" },
                    actionType = actionTypes[actionSpinner.selectedItemPosition].first,
                    targetSlotId = slotChoices[slotSpinner.selectedItemPosition].first,
                    payload = payloadEt.text.toString().trim(),
                    browserUrl = urlEt.text.toString().trim().ifBlank { "https://pr.social" },
                    scheduleType = schedTypes[schedSpinner.selectedItemPosition].first,
                    hour = (hourEt.text.toString().toIntOrNull() ?: 7).coerceIn(0, 23),
                    minute = (minEt.text.toString().toIntOrNull() ?: 0).coerceIn(0, 59),
                    intervalMinutes = (intEt.text.toString().toIntOrNull() ?: 60).coerceIn(5, 1440),
                    enabled = existing?.enabled ?: true,
                    lastRunTs = existing?.lastRunTs ?: 0L,
                    lastResult = existing?.lastResult ?: ""
                )
                AppStore.upsertScheduledTask(this, task)
                try { ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java)) } catch (_: Throwable) {}
                Toast.makeText(this, "Jadwal disimpan & aktif!", Toast.LENGTH_SHORT).show()
                renderContent()
            }
            .setNegativeButton("Batal", null)
            .show()
    }
}
