package com.miiuuu.miuse.ui.tabs

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.content.ContextCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.network.NetworkToolsActivity
import com.miiuuu.miuse.security.AppLockManager
import com.miiuuu.miuse.service.KeepAliveService
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseIconView
import com.miiuuu.miuse.ui.components.MiuseSwitch
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.Lang
import com.miiuuu.miuse.ui.theme.ThemeEngine

object SettingsTabView {

    interface Host {
        fun onSettingsChanged()
        fun openCustomWallpaperPicker()
        fun openSetPinDialog()
        fun openBackupExport()
        fun openBackupImport()
        fun openAboutDialog()
    }

    fun build(context: Context, parent: LinearLayout, host: Host) {
        val d = context.resources.displayMetrics.density
        val c = ThemeEngine.colors(context)
        val s = AppStore.getSettings(context)

        parent.addView(TextView(context).apply { text = Lang.t(context, "Setelan", "Settings"); textSize = 26f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        parent.addView(TextView(context).apply { text = Lang.t(context, "Gaya visual, wallpaper, keamanan & cadangan lokal", "Visual style, wallpapers, security & local backups"); textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (2 * d).toInt(), 0, (16 * d).toInt()) })

        fun addSectionLabel(txt: String) {
            parent.addView(TextView(context).apply {
                text = txt; textSize = 11f; letterSpacing = 0.14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textSecondary)
                setPadding((4 * d).toInt(), (6 * d).toInt(), 0, (8 * d).toInt())
            })
        }

        // TEMA EDITORIAL
        addSectionLabel(Lang.t(context, "TEMA EDITORIAL & PENGALAMAN", "EDITORIAL THEMES & EXPERIENCE"))
        val themeCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val activePal = when (s.themePalette) {
            "carbon_ink", "royal_gold" -> "carbon_ink"
            "matcha_studio", "obsidian_lime" -> "matcha_studio"
            "sunset_paper", "sakura_glass" -> "sunset_paper"
            else -> "dora_sky"
        }
        val palGrid = GridLayout(context).apply { columnCount = 2; layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() } }
        listOf(
            Triple("dora_sky", "Dora Sky", "#0088E8"),
            Triple("carbon_ink", "Carbon Ink", "#111318"),
            Triple("matcha_studio", "Matcha Studio", "#059669"),
            Triple("sunset_paper", "Sunset Paper", "#D97706")
        ).forEach { (key, label, swatchHex) ->
            val active = activePal == key
            val pill = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
                background = ThemeEngine.pillDrawable(if (active) c.primaryPill else c.cardBg, if (active) Color.TRANSPARENT else c.cardStroke, 16f, d)
                setPadding((10 * d).toInt(), (11 * d).toInt(), (10 * d).toInt(), (11 * d).toInt())
                layoutParams = GridLayout.LayoutParams().apply { width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f); setMargins((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt()) }
                isClickable = true
                setOnClickListener {
                    UiKit.haptic(this)
                    AppStore.saveSettings(context, AppStore.getSettings(context).copy(themePalette = key))
                    host.onSettingsChanged()
                }
            }
            pill.addView(View(context).apply { background = ThemeEngine.pillDrawable(Color.parseColor(swatchHex), Color.WHITE, 6f, d); layoutParams = LinearLayout.LayoutParams((12 * d).toInt(), (12 * d).toInt()).apply { marginEnd = (7 * d).toInt() } })
            pill.addView(TextView(context).apply { text = label; textSize = 12.5f; setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL); setTextColor(if (active) c.primaryPillText else c.textPrimary) })
            palGrid.addView(pill)
        }
        themeCard.addView(palGrid)
        themeCard.addView(UiKit.segmentedRow(context, c, "Cerah", MiuseIcon.SUN, "Gelap", MiuseIcon.MOON, !s.darkMode) { isLight ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(darkMode = !isLight))
            host.onSettingsChanged()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() } })

        fun miniToggle(label: String, checked: Boolean, onChanged: (Boolean) -> Unit): LinearLayout {
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding((4 * d).toInt(), (8 * d).toInt(), (4 * d).toInt(), (2 * d).toInt())
                addView(TextView(context).apply { text = label; textSize = 13f; setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (10 * d).toInt() } })
                addView(MiuseSwitch(context, checked, c.accent, Color.parseColor("#886A6288"), onChanged))
            }
        }
        themeCard.addView(miniToggle("Maskot Doraemon di Pojok Kanan Atas", s.showDoraemonMascot) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(showDoraemonMascot = on))
            host.onSettingsChanged()
        })
        themeCard.addView(miniToggle("Getaran Haptik (Sentuhan Taktil)", s.hapticEnabled) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(hapticEnabled = on))
        })
        themeCard.addView(miniToggle("Header Chat Native di Atas Layar Akun", s.showNativeChatHeader) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(showNativeChatHeader = on))
        })
        themeCard.addView(miniToggle("Sensor Privasi Nama & Email", s.privacyMaskEnabled) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(privacyMaskEnabled = on))
            host.onSettingsChanged()
        })
        themeCard.addView(miniToggle("Badge Sisa Token Realtime di Tombol 'm'", s.showTokenBadgeOnHandle) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(showTokenBadgeOnHandle = on))
        })
        themeCard.addView(miniToggle("Watchdog Auto-Reload jika Jaringan Error", s.autoReloadOnError) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(autoReloadOnError = on))
        })
        themeCard.addView(miniToggle("Layar Tetap Nyala saat Menjalankan Slot", s.keepScreenOnActive) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(keepScreenOnActive = on))
        })
        parent.addView(themeCard)

        // BAHASA & TATA LETAK
        addSectionLabel(Lang.t(context, "BAHASA & TATA LETAK", "LANGUAGE & LAYOUT"))
        parent.addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt(), (10 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
            addView(UiKit.segmentedRow(context, c, "Indonesia", MiuseIcon.GLOBE, "English", MiuseIcon.GLOBE, s.language == "id") { isId ->
                AppStore.saveSettings(context, AppStore.getSettings(context).copy(language = if (isId) "id" else "en"))
                host.onSettingsChanged()
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (8 * d).toInt() } })
            addView(UiKit.segmentedRow(context, c, "Bento Grid", MiuseIcon.GRID, "List", MiuseIcon.LIST, s.layoutMode == "grid") { isGrid ->
                AppStore.saveSettings(context, AppStore.getSettings(context).copy(layoutMode = if (isGrid) "grid" else "list"))
                host.onSettingsChanged()
            })
        })

        // WALLPAPER
        val wpCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        wpCard.addView(TextView(context).apply { text = "Wallpaper (Opsional)"; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); setPadding((2 * d).toInt(), 0, 0, (12 * d).toInt()) })
        val wpGrid = GridLayout(context).apply { columnCount = 3; layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
        listOf(
            "fajar-tenang" to "Fajar Tenang",
            "sirkuit-neon" to "Sirkuit Neon",
            "sutra" to "Sutra",
            "bulan" to "Bulan",
            "kota-malam" to "Kota Malam",
            "prisma" to "Prisma"
        ).forEach { (key, label) ->
            val selected = s.wallpaper == key
            val item = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins((4 * d).toInt(), (4 * d).toInt(), (4 * d).toInt(), (10 * d).toInt())
                }
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    val nextWp = if (selected) "none" else key
                    AppStore.saveSettings(context, AppStore.getSettings(context).copy(wallpaper = nextWp))
                    Toast.makeText(context, if (nextWp == "none") "Wallpaper direset ke polos" else "Wallpaper: $label", Toast.LENGTH_SHORT).show()
                    host.onSettingsChanged()
                }
            }
            val thumbFrame = FrameLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (108 * d).toInt())
                if (selected) {
                    background = ThemeEngine.pillDrawable(Color.TRANSPARENT, c.accent, 15f, d)
                    setPadding((2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt(), (2 * d).toInt())
                }
            }
            val img = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                try { context.assets.open("wallpapers/$key.jpg").use { setImageBitmap(BitmapFactory.decodeStream(it)) } } catch (_: Throwable) {}
            }
            UiKit.clipRounded(img, 13f)
            thumbFrame.addView(img)
            item.addView(thumbFrame)
            item.addView(TextView(context).apply {
                text = label; textSize = 11.5f; gravity = Gravity.CENTER; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
                setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (selected) c.accent else c.textPrimary)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (5 * d).toInt() }
            })
            wpGrid.addView(item)
        }
        wpCard.addView(wpGrid)
        wpCard.addView(UiKit.pillButton(context, "Custom Wallpaper", MiuseIcon.GALLERY, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 44) {
            host.openCustomWallpaperPicker()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = (6 * d).toInt() } })
        parent.addView(wpCard)

        // SLOT TETAP HIDUP
        addSectionLabel(Lang.t(context, "SLOT TETAP HIDUP", "KEEP SLOTS ALIVE"))
        val aliveCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (10 * d).toInt() }
        }
        val aliveLeft = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (12 * d).toInt() } }
        aliveLeft.addView(TextView(context).apply { text = Lang.t(context, "Jaga slot tetap hidup", "Keep slots alive"); textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        aliveLeft.addView(TextView(context).apply { text = "Membantu Android & HyperOS tidak menutup slot hangat di latar belakang."; textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, 0) })
        aliveCard.addView(aliveLeft)
        aliveCard.addView(MiuseSwitch(context, s.keepSlotsAlive, c.accent, Color.parseColor("#886A6288")) { on ->
            AppStore.saveSettings(context, AppStore.getSettings(context).copy(keepSlotsAlive = on))
            val svc = Intent(context, KeepAliveService::class.java)
            if (on) ContextCompat.startForegroundService(context, svc) else context.stopService(svc)
        })
        parent.addView(aliveCard)

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val ignoring = pm.isIgnoringBatteryOptimizations(context.packageName)
        parent.addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
            addView(TextView(context).apply {
                text = if (ignoring) "Optimasi baterai: sudah dibebaskan ✓" else "Optimasi baterai: masih dibatasi. Bebaskan agar slot hangat & Cron stabil."
                textSize = 12.5f; setTextColor(c.textSecondary); setPadding(0, 0, 0, (12 * d).toInt())
            })
            addView(UiKit.pillButton(context, "Bebaskan dari optimasi baterai", MiuseIcon.BATTERY, c.accent, Color.TRANSPARENT, Color.WHITE, heightDp = 44) {
                try { context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))) }
                catch (_: Throwable) { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) })
        })

        // JARINGAN
        addSectionLabel(Lang.t(context, "JARINGAN", "NETWORK"))
        val netCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (6 * d).toInt(), (16 * d).toInt(), (6 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val netItems = listOf("VPN & Cek IP", "Proxy Semua Akun", "Proxy per Akun")
        netItems.forEachIndexed { idx, itemTxt ->
            val r = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (13 * d).toInt(), 0, (13 * d).toInt())
                isClickable = true
                setOnClickListener { UiKit.haptic(this); context.startActivity(Intent(context, NetworkToolsActivity::class.java)) }
            }
            r.addView(TextView(context).apply { text = itemTxt; textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            r.addView(TextView(context).apply { text = "Terbuka"; textSize = 11.5f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#0D9488")); setPadding(0, 0, (6 * d).toInt(), 0) })
            r.addView(MiuseIconView(context, MiuseIcon.CHEVRON_RIGHT, c.textSecondary, strokeDp = 1.8f).apply { layoutParams = LinearLayout.LayoutParams((16 * d).toInt(), (16 * d).toInt()) })
            netCard.addView(r)
            if (idx < netItems.lastIndex) netCard.addView(View(context).apply { setBackgroundColor(c.cardStroke); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (1 * d).toInt()) })
        }
        parent.addView(netCard)

        // KEAMANAN
        addSectionLabel(Lang.t(context, "KEAMANAN & KUNCI APLIKASI", "SECURITY & APP LOCK"))
        val lockCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        val lkTop = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val lkLeft = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (12 * d).toInt() } }
        lkLeft.addView(TextView(context).apply { text = "Kunci Aplikasi (PIN & Sidik Jari)"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        lkLeft.addView(TextView(context).apply {
            text = if (s.appLockEnabled) "Aktif — melindungi semua akun & riwayat chat tim" else "Nonaktif — pasang PIN 4-6 digit"
            textSize = 12f; setTextColor(if (s.appLockEnabled) Color.parseColor("#0D9488") else c.textSecondary); setPadding(0, (3 * d).toInt(), 0, 0)
        })
        lkTop.addView(lkLeft)
        lkTop.addView(MiuseSwitch(context, s.appLockEnabled, c.accent, Color.parseColor("#886A6288")) { on ->
            if (on) host.openSetPinDialog()
            else {
                AppStore.saveSettings(context, AppStore.getSettings(context).copy(appLockEnabled = false))
                Toast.makeText(context, "Kunci Aplikasi dinonaktifkan.", Toast.LENGTH_SHORT).show()
                host.onSettingsChanged()
            }
        })
        lockCard.addView(lkTop)

        if (s.appLockEnabled) {
            val bioRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (12 * d).toInt(), 0, (10 * d).toInt()) }
            bioRow.addView(TextView(context).apply { text = "Buka dengan Sidik Jari / Biometrik"; textSize = 13f; setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            bioRow.addView(MiuseSwitch(context, s.appLockBiometricEnabled, c.accent, Color.parseColor("#886A6288")) { on ->
                AppStore.saveSettings(context, AppStore.getSettings(context).copy(appLockBiometricEnabled = on))
            })
            lockCard.addView(bioRow)
            val lkBtns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            lkBtns.addView(UiKit.pillButton(context, "Ubah PIN", MiuseIcon.LOCK, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 40, textSizeSp = 12.5f) {
                host.openSetPinDialog()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() } })
            lkBtns.addView(UiKit.pillButton(context, "Kunci Sekarang", MiuseIcon.FINGERPRINT, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 40, textSizeSp = 12.5f) {
                AppLockManager.lockNow()
                AppLockManager.launchLockIfNeeded(context)
            }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            lockCard.addView(lkBtns)
        }
        parent.addView(lockCard)

        // BACKUP & RESTORE
        addSectionLabel(Lang.t(context, "BACKUP & RESTORE LOKAL", "LOCAL BACKUP & RESTORE"))
        val bkCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = (14 * d).toInt() }
        }
        bkCard.addView(TextView(context).apply { text = "Cadangkan & Pulihkan Data Miuse"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary) })
        bkCard.addView(TextView(context).apply {
            text = "Simpan slot, proxy, anggota tim, stok, skill, jadwal, bookmark, catatan & pustaka prompt ke 1 file .json lokal."
            textSize = 12f; setTextColor(c.textSecondary); setPadding(0, (4 * d).toInt(), 0, (12 * d).toInt())
        })
        val bkBtns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        bkBtns.addView(UiKit.pillButton(context, "Ekspor Backup", MiuseIcon.BACKUP, c.primaryPill, Color.TRANSPARENT, c.primaryPillText, heightDp = 44, textSizeSp = 13f) {
            host.openBackupExport()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = (8 * d).toInt() } })
        bkBtns.addView(UiKit.pillButton(context, "Pulihkan", MiuseIcon.REFRESH, c.cardBg, c.cardStroke, c.textPrimary, heightDp = 44, textSizeSp = 13f) {
            host.openBackupImport()
        }.apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        bkCard.addView(bkBtns)
        parent.addView(bkCard)

        // TENTANG
        addSectionLabel(Lang.t(context, "TENTANG", "ABOUT"))
        parent.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = ThemeEngine.glassCard(c, 22f, d)
            setPadding((16 * d).toInt(), (15 * d).toInt(), (16 * d).toInt(), (15 * d).toInt())
            isClickable = true
            UiKit.addPressAnimation(this)
            setOnClickListener { UiKit.haptic(this); host.openAboutDialog() }
            addView(MiuseIconView(context, MiuseIcon.INFO, c.textPrimary, strokeDp = 1.75f).apply { layoutParams = LinearLayout.LayoutParams((18 * d).toInt(), (18 * d).toInt()).apply { marginEnd = (10 * d).toInt() } })
            addView(TextView(context).apply { text = Lang.t(context, "Tentang Miuse", "About Miuse"); textSize = 14.5f; setTypeface(null, Typeface.BOLD); setTextColor(c.textPrimary); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            addView(TextView(context).apply { text = Lang.t(context, "Versi 5.1.0", "Version 5.1.0"); textSize = 12.5f; setTextColor(c.textSecondary); setPadding(0, 0, (6 * d).toInt(), 0) })
            addView(MiuseIconView(context, MiuseIcon.CHEVRON_RIGHT, c.textSecondary, strokeDp = 1.8f).apply { layoutParams = LinearLayout.LayoutParams((16 * d).toInt(), (16 * d).toInt()) })
        })
    }
}
