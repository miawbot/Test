package com.miiuuu.miuse.network

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.slot.SlotLauncher
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine
import kotlinx.coroutines.launch

class NetworkToolsActivity : AppCompatActivity() {

    private lateinit var ipStatusText: TextView
    private lateinit var slotProxyContainer: LinearLayout
    private var globalProxyOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        runIpCheck()
    }

    private fun buildUi() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val s = AppStore.getSettings(this)
        globalProxyOn = s.globalProxyEnabled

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
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding((18 * d).toInt(), sys.top + (16 * d).toInt(), (18 * d).toInt(), sys.bottom + (24 * d).toInt())
            insets
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, 0, 0, (18 * d).toInt()) }
        header.addView(UiKit.circleIconButton(this, c, MiuseIcon.BACK) { finish() }.apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = (14 * d).toInt()
        })
        header.addView(TextView(this).apply { text = "JARINGAN, VPN & PROXY"; textSize = 18f; letterSpacing = 0.1f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        col.addView(header)

        val vpnCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        vpnCard.addView(TextView(this).apply { text = "VPN & Cek IP Keluar"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        ipStatusText = TextView(this).apply { text = "Memeriksa status VPN & IP publik..."; textSize = 13f; setTextColor(c.textSecondary); setPadding(0, (8 * d).toInt(), 0, (12 * d).toInt()) }
        vpnCard.addView(ipStatusText)
        vpnCard.addView(
            UiKit.pillButton(this, "Cek Ulang IP & VPN", MiuseIcon.REFRESH, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 44, textSizeSp = 13.5f) {
                runIpCheck()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
        )
        col.addView(vpnCard)

        val globalCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val gHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        gHeader.addView(TextView(this).apply { text = "Proxy Semua Akun"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        gHeader.addView(MiuseSwitch(this, s.globalProxyEnabled, c.accent, Color.parseColor("#886A6288")) { on -> globalProxyOn = on })
        globalCard.addView(gHeader)

        val hostEt = EditText(this).apply { hint = "Host / IP Proxy (mis. 103.x.x.x)"; setText(s.globalProxyHost); setTextColor(c.textPrimary); setHintTextColor(c.textSecondary) }
        val portEt = EditText(this).apply { hint = "Port (mis. 8080)"; inputType = InputType.TYPE_CLASS_NUMBER; if (s.globalProxyPort > 0) setText(s.globalProxyPort.toString()); setTextColor(c.textPrimary); setHintTextColor(c.textSecondary) }
        globalCard.addView(hostEt)
        globalCard.addView(portEt)
        globalCard.addView(
            UiKit.pillButton(this, "Simpan Proxy Global", MiuseIcon.CHECK, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 44, textSizeSp = 13.5f) {
                val cur = AppStore.getSettings(this@NetworkToolsActivity)
                AppStore.saveSettings(
                    this@NetworkToolsActivity,
                    cur.copy(globalProxyEnabled = globalProxyOn, globalProxyHost = hostEt.text.toString().trim(), globalProxyPort = portEt.text.toString().trim().toIntOrNull() ?: 0)
                )
                SlotLauncher.reloadProxyForSlot(this@NetworkToolsActivity, 0)
                Toast.makeText(this@NetworkToolsActivity, "Proxy global disimpan & diterapkan!", Toast.LENGTH_SHORT).show()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (10 * d).toInt() }
            }
        )
        col.addView(globalCard)

        val perCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
        }
        perCard.addView(TextView(this).apply { text = "Proxy per Akun"; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); setPadding(0, 0, 0, (8 * d).toInt()) })
        slotProxyContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        perCard.addView(slotProxyContainer)
        col.addView(perCard)

        scroll.addView(col)
        root.addView(scroll)
        setContentView(root)
        renderSlotProxies()
    }

    private fun runIpCheck() {
        ipStatusText.text = "Mengecek VPN & IP publik..."
        lifecycleScope.launch {
            val res = NetworkCheck.checkPublicIp(this@NetworkToolsActivity)
            val vpnLabel = if (res.vpnActive) "TERHUBUNG ✓" else "Tidak aktif"
            ipStatusText.text = if (res.rawError.isNotBlank()) {
                "Status VPN: $vpnLabel\nGagal cek IP: ${res.rawError}"
            } else {
                "Status VPN: $vpnLabel\nIP Keluar: ${res.publicIp}\nLokasi: ${res.country}\nISP: ${res.isp}"
            }
        }
    }

    private fun renderSlotProxies() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        slotProxyContainer.removeAllViews()
        val slots = AppStore.getSlots(this)
        if (slots.isEmpty()) {
            slotProxyContainer.addView(TextView(this).apply { text = "Belum ada akun tertaut."; textSize = 13f; setTextColor(c.textSecondary) })
            return
        }
        slots.forEach { slot ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt()) }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
            info.addView(TextView(this).apply { text = slot.name; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
            info.addView(TextView(this).apply {
                text = if (slot.proxyHost.isNotBlank() && slot.proxyPort > 0) "${slot.proxyHost}:${slot.proxyPort}" else "Ikut global / tanpa proxy"
                textSize = 12f
                setTextColor(c.textSecondary)
            })
            row.addView(info)
            row.addView(TextView(this).apply {
                text = "Atur"
                textSize = 12.5f
                setTypeface(null, Typeface.BOLD)
                setTextColor(c.accent)
                setPadding((12 * d).toInt(), (6 * d).toInt(), (6 * d).toInt(), (6 * d).toInt())
                setOnClickListener {
                    val box = LinearLayout(this@NetworkToolsActivity).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 20, 48, 8) }
                    val h = EditText(this@NetworkToolsActivity).apply { hint = "Host / IP"; setText(slot.proxyHost) }
                    val p = EditText(this@NetworkToolsActivity).apply { hint = "Port"; inputType = InputType.TYPE_CLASS_NUMBER; if (slot.proxyPort > 0) setText(slot.proxyPort.toString()) }
                    box.addView(h); box.addView(p)
                    AlertDialog.Builder(this@NetworkToolsActivity)
                        .setTitle("Proxy ${slot.name}")
                        .setView(box)
                        .setPositiveButton("Simpan") { _, _ ->
                            AppStore.updateSlot(this@NetworkToolsActivity, slot.slotId) {
                                it.copy(proxyHost = h.text.toString().trim(), proxyPort = p.text.toString().trim().toIntOrNull() ?: 0)
                            }
                            SlotLauncher.reloadProxyForSlot(this@NetworkToolsActivity, slot.slotId)
                            Toast.makeText(this@NetworkToolsActivity, "Proxy ${slot.name} disimpan!", Toast.LENGTH_SHORT).show()
                            renderSlotProxies()
                        }
                        .setNeutralButton("Reset") { _, _ ->
                            AppStore.updateSlot(this@NetworkToolsActivity, slot.slotId) { it.copy(proxyHost = "", proxyPort = 0) }
                            SlotLauncher.reloadProxyForSlot(this@NetworkToolsActivity, slot.slotId)
                            Toast.makeText(this@NetworkToolsActivity, "Proxy ${slot.name} direset!", Toast.LENGTH_SHORT).show()
                            renderSlotProxies()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                }
            })
            slotProxyContainer.addView(row)
        }
    }
}
