package com.miiuuu.miuse.ui.theme

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.miiuuu.miuse.data.AppSettings
import com.miiuuu.miuse.data.AppStore
import java.io.File

data class ThemeColors(
    val primaryPill: Int,
    val primaryPillText: Int,
    val accent: Int,
    val accentSoft: Int,
    val cardBg: Int,
    val cardStroke: Int,
    val heroStart: Int,
    val heroEnd: Int,
    val heroText: Int,
    val heroSubText: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val navBg: Int,
    val navStroke: Int,
    val badgeGreenBg: Int,
    val badgeGreenText: Int,
    val gradStart: Int,
    val gradMid: Int,
    val gradEnd: Int,
    val glowOne: Int,
    val glowTwo: Int,
    val isDark: Boolean
)

object ThemeEngine {
    fun colors(context: Context): ThemeColors = colors(AppStore.getSettings(context))

    fun colors(s: AppSettings): ThemeColors {
        // Map legacy palette names cleanly to the new v5.0 editorial studio palettes
        val pal = when (s.themePalette) {
            "carbon_ink", "royal_gold" -> "carbon_ink"
            "matcha_studio", "obsidian_lime" -> "matcha_studio"
            "sunset_paper", "sakura_glass" -> "sunset_paper"
            else -> "dora_sky"
        }

        return when (pal) {
            "carbon_ink" -> if (s.darkMode) {
                ThemeColors(
                    primaryPill = Color.parseColor("#F8FAFC"),
                    primaryPillText = Color.parseColor("#090B10"),
                    accent = Color.parseColor("#94A3B8"),
                    accentSoft = Color.parseColor("#1EF8FAFC"),
                    cardBg = Color.parseColor("#E614171F"),
                    cardStroke = Color.parseColor("#2AFFFFFF"),
                    heroStart = Color.parseColor("#1D2230"),
                    heroEnd = Color.parseColor("#0D1017"),
                    heroText = Color.parseColor("#F8FAFC"),
                    heroSubText = Color.parseColor("#9CA3AF"),
                    textPrimary = Color.parseColor("#F8FAFC"),
                    textSecondary = Color.parseColor("#94A3B8"),
                    navBg = Color.parseColor("#F511141C"),
                    navStroke = Color.parseColor("#33FFFFFF"),
                    badgeGreenBg = Color.parseColor("#15342B"),
                    badgeGreenText = Color.parseColor("#34D399"),
                    gradStart = Color.parseColor("#090B10"),
                    gradMid = Color.parseColor("#0D1017"),
                    gradEnd = Color.parseColor("#12151E"),
                    glowOne = Color.parseColor("#1A94A3B8"),
                    glowTwo = Color.parseColor("#1438BDF8"),
                    isDark = true
                )
            } else {
                ThemeColors(
                    primaryPill = Color.parseColor("#111318"),
                    primaryPillText = Color.WHITE,
                    accent = Color.parseColor("#2563EB"),
                    accentSoft = Color.parseColor("#142563EB"),
                    cardBg = Color.parseColor("#FCFFFFFF"),
                    cardStroke = Color.parseColor("#E2E6EC"),
                    heroStart = Color.parseColor("#14171F"),
                    heroEnd = Color.parseColor("#252B3B"),
                    heroText = Color.WHITE,
                    heroSubText = Color.parseColor("#CBD5E1"),
                    textPrimary = Color.parseColor("#111318"),
                    textSecondary = Color.parseColor("#5B6472"),
                    navBg = Color.parseColor("#F7FFFFFF"),
                    navStroke = Color.parseColor("#DCE2EA"),
                    badgeGreenBg = Color.parseColor("#E6F9F0"),
                    badgeGreenText = Color.parseColor("#059669"),
                    gradStart = Color.parseColor("#F5F6F8"),
                    gradMid = Color.parseColor("#EFF1F5"),
                    gradEnd = Color.parseColor("#E9ECF2"),
                    glowOne = Color.parseColor("#1F94A3B8"),
                    glowTwo = Color.parseColor("#1A3B82F6"),
                    isDark = false
                )
            }

            "matcha_studio" -> if (s.darkMode) {
                ThemeColors(
                    primaryPill = Color.parseColor("#34D399"),
                    primaryPillText = Color.parseColor("#081B14"),
                    accent = Color.parseColor("#10B981"),
                    accentSoft = Color.parseColor("#2210B981"),
                    cardBg = Color.parseColor("#E6101D18"),
                    cardStroke = Color.parseColor("#2E34D399"),
                    heroStart = Color.parseColor("#133226"),
                    heroEnd = Color.parseColor("#0B1C16"),
                    heroText = Color.parseColor("#ECFDF5"),
                    heroSubText = Color.parseColor("#A7F3D0"),
                    textPrimary = Color.parseColor("#ECFDF5"),
                    textSecondary = Color.parseColor("#8FB8A6"),
                    navBg = Color.parseColor("#F50C1713"),
                    navStroke = Color.parseColor("#3834D399"),
                    badgeGreenBg = Color.parseColor("#143D2D"),
                    badgeGreenText = Color.parseColor("#6EE7B7"),
                    gradStart = Color.parseColor("#08120E"),
                    gradMid = Color.parseColor("#0C1A15"),
                    gradEnd = Color.parseColor("#091512"),
                    glowOne = Color.parseColor("#2210B981"),
                    glowTwo = Color.parseColor("#1A0EA5E9"),
                    isDark = true
                )
            } else {
                ThemeColors(
                    primaryPill = Color.parseColor("#113528"),
                    primaryPillText = Color.parseColor("#D1FAE5"),
                    accent = Color.parseColor("#059669"),
                    accentSoft = Color.parseColor("#18059669"),
                    cardBg = Color.parseColor("#FCFFFFFF"),
                    cardStroke = Color.parseColor("#D4E7DD"),
                    heroStart = Color.parseColor("#0F2E23"),
                    heroEnd = Color.parseColor("#1B4D3B"),
                    heroText = Color.WHITE,
                    heroSubText = Color.parseColor("#A7F3D0"),
                    textPrimary = Color.parseColor("#10261D"),
                    textSecondary = Color.parseColor("#4D6B5E"),
                    navBg = Color.parseColor("#F7FAFDFA"),
                    navStroke = Color.parseColor("#CFE4D9"),
                    badgeGreenBg = Color.parseColor("#DCFCE7"),
                    badgeGreenText = Color.parseColor("#047857"),
                    gradStart = Color.parseColor("#F2F8F4"),
                    gradMid = Color.parseColor("#EAF4EE"),
                    gradEnd = Color.parseColor("#E4F0E9"),
                    glowOne = Color.parseColor("#3310B981"),
                    glowTwo = Color.parseColor("#2638BDF8"),
                    isDark = false
                )
            }

            "sunset_paper" -> if (s.darkMode) {
                ThemeColors(
                    primaryPill = Color.parseColor("#F59E0B"),
                    primaryPillText = Color.parseColor("#1D1206"),
                    accent = Color.parseColor("#FB923C"),
                    accentSoft = Color.parseColor("#24F59E0B"),
                    cardBg = Color.parseColor("#E61D1714"),
                    cardStroke = Color.parseColor("#33F59E0B"),
                    heroStart = Color.parseColor("#2C1D16"),
                    heroEnd = Color.parseColor("#18110E"),
                    heroText = Color.parseColor("#FFF7ED"),
                    heroSubText = Color.parseColor("#FED7AA"),
                    textPrimary = Color.parseColor("#FFF7ED"),
                    textSecondary = Color.parseColor("#C2A99A"),
                    navBg = Color.parseColor("#F5171210"),
                    navStroke = Color.parseColor("#3AF59E0B"),
                    badgeGreenBg = Color.parseColor("#332414"),
                    badgeGreenText = Color.parseColor("#FCD34D"),
                    gradStart = Color.parseColor("#120E0C"),
                    gradMid = Color.parseColor("#191310"),
                    gradEnd = Color.parseColor("#141010"),
                    glowOne = Color.parseColor("#26F59E0B"),
                    glowTwo = Color.parseColor("#1FF43F5E"),
                    isDark = true
                )
            } else {
                ThemeColors(
                    primaryPill = Color.parseColor("#291A14"),
                    primaryPillText = Color.parseColor("#FEF3C7"),
                    accent = Color.parseColor("#D97706"),
                    accentSoft = Color.parseColor("#18D97706"),
                    cardBg = Color.parseColor("#FCFFFFFF"),
                    cardStroke = Color.parseColor("#EBDCD0"),
                    heroStart = Color.parseColor("#2A1B14"),
                    heroEnd = Color.parseColor("#4D2D1E"),
                    heroText = Color.WHITE,
                    heroSubText = Color.parseColor("#FDE68A"),
                    textPrimary = Color.parseColor("#241711"),
                    textSecondary = Color.parseColor("#735B4E"),
                    navBg = Color.parseColor("#F8FFFBF7"),
                    navStroke = Color.parseColor("#E7D6C8"),
                    badgeGreenBg = Color.parseColor("#FEF3C7"),
                    badgeGreenText = Color.parseColor("#B45309"),
                    gradStart = Color.parseColor("#FAF5F0"),
                    gradMid = Color.parseColor("#F6EEE6"),
                    gradEnd = Color.parseColor("#F2E8DE"),
                    glowOne = Color.parseColor("#33F59E0B"),
                    glowTwo = Color.parseColor("#24FB7185"),
                    isDark = false
                )
            }

            else -> if (s.darkMode) { // dora_sky (Default Dark)
                ThemeColors(
                    primaryPill = Color.parseColor("#38BDF8"),
                    primaryPillText = Color.parseColor("#061826"),
                    accent = Color.parseColor("#0EA5E9"),
                    accentSoft = Color.parseColor("#2438BDF8"),
                    cardBg = Color.parseColor("#E6111B2E"),
                    cardStroke = Color.parseColor("#3038BDF8"),
                    heroStart = Color.parseColor("#0E294B"),
                    heroEnd = Color.parseColor("#0A1629"),
                    heroText = Color.parseColor("#F0F9FF"),
                    heroSubText = Color.parseColor("#93C5FD"),
                    textPrimary = Color.parseColor("#F1F5F9"),
                    textSecondary = Color.parseColor("#94A3B8"),
                    navBg = Color.parseColor("#F50C1524"),
                    navStroke = Color.parseColor("#3838BDF8"),
                    badgeGreenBg = Color.parseColor("#0E352D"),
                    badgeGreenText = Color.parseColor("#34D399"),
                    gradStart = Color.parseColor("#08101E"),
                    gradMid = Color.parseColor("#0C1628"),
                    gradEnd = Color.parseColor("#091322"),
                    glowOne = Color.parseColor("#290EA5E9"),
                    glowTwo = Color.parseColor("#1E38BDF8"),
                    isDark = true
                )
            } else { // dora_sky (Default Light — Crisp Porcelain & Cerulean Slate)
                ThemeColors(
                    primaryPill = Color.parseColor("#0F172A"),
                    primaryPillText = Color.WHITE,
                    accent = Color.parseColor("#0088E8"),
                    accentSoft = Color.parseColor("#160088E8"),
                    cardBg = Color.parseColor("#FCFFFFFF"),
                    cardStroke = Color.parseColor("#D8E4F2"),
                    heroStart = Color.parseColor("#0F1E36"),
                    heroEnd = Color.parseColor("#0B3B6E"),
                    heroText = Color.WHITE,
                    heroSubText = Color.parseColor("#BAE6FD"),
                    textPrimary = Color.parseColor("#0F172A"),
                    textSecondary = Color.parseColor("#54657C"),
                    navBg = Color.parseColor("#F7FFFFFF"),
                    navStroke = Color.parseColor("#D4E1F0"),
                    badgeGreenBg = Color.parseColor("#E5F9F2"),
                    badgeGreenText = Color.parseColor("#0D9488"),
                    gradStart = Color.parseColor("#F3F7FC"),
                    gradMid = Color.parseColor("#EDF3FA"),
                    gradEnd = Color.parseColor("#E6EFF9"),
                    glowOne = Color.parseColor("#2B38BDF8"),
                    glowTwo = Color.parseColor("#1E0088E8"),
                    isDark = false
                )
            }
        }
    }

    fun glassCard(c: ThemeColors, radiusDp: Float = 22f, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(c.cardBg)
            setStroke((1.0f * density).toInt().coerceAtLeast(1), c.cardStroke)
        }
    }

    fun heroGradientCard(c: ThemeColors, radiusDp: Float = 26f, density: Float): GradientDrawable {
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c.heroStart, c.heroEnd)).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setStroke((1.0f * density).toInt().coerceAtLeast(1), Color.parseColor("#26FFFFFF"))
        }
    }

    fun pillDrawable(fill: Int, stroke: Int = Color.TRANSPARENT, radiusDp: Float = 28f, density: Float): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(fill)
            if (stroke != Color.TRANSPARENT) {
                setStroke((1.0f * density).toInt().coerceAtLeast(1), stroke)
            }
        }
    }
}

class AuroraBackgroundView(context: Context) : FrameLayout(context) {
    private val imageView = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }
    private val scrimView = View(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
    }

    init {
        addView(imageView)
        addView(scrimView)
        refresh()
    }

    fun refresh() {
        val s = AppStore.getSettings(context)
        val c = ThemeEngine.colors(s)
        background = EditorialCanvasDrawable(c)

        if (s.wallpaper == "none") {
            imageView.setImageDrawable(null)
            imageView.visibility = View.GONE
            scrimView.visibility = View.GONE
        } else if (s.wallpaper == "custom" && s.customWallpaperUri.isNotBlank()) {
            try {
                val bmp = if (s.customWallpaperUri.startsWith("/")) {
                    val f = File(s.customWallpaperUri)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                } else {
                    context.contentResolver.openInputStream(Uri.parse(s.customWallpaperUri))?.use { BitmapFactory.decodeStream(it) }
                }
                if (bmp != null) {
                    imageView.setImageBitmap(bmp)
                    imageView.visibility = View.VISIBLE
                    scrimView.setBackgroundColor(if (c.isDark) Color.parseColor("#66000000") else Color.parseColor("#44FFFFFF"))
                    scrimView.visibility = View.VISIBLE
                } else {
                    imageView.visibility = View.GONE
                    scrimView.visibility = View.GONE
                }
            } catch (_: Throwable) {
                imageView.visibility = View.GONE
                scrimView.visibility = View.GONE
            }
        } else {
            try {
                context.assets.open("wallpapers/${s.wallpaper}.jpg").use { stream ->
                    imageView.setImageBitmap(BitmapFactory.decodeStream(stream))
                    imageView.visibility = View.VISIBLE
                    scrimView.setBackgroundColor(if (c.isDark) Color.parseColor("#66000000") else Color.parseColor("#33FFFFFF"))
                    scrimView.visibility = View.VISIBLE
                }
            } catch (_: Throwable) {
                imageView.visibility = View.GONE
                scrimView.visibility = View.GONE
            }
        }
    }
}

private class EditorialCanvasDrawable(private val c: ThemeColors) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0 || h <= 0) return

        paint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(c.gradStart, c.gradMid, c.gradEnd), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        // Very subtle architectural corner glow (clean, never muddy or loud)
        paint.shader = RadialGradient(w * 0.92f, h * 0.12f, w * 0.70f, c.glowOne, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        paint.shader = RadialGradient(w * 0.10f, h * 0.88f, w * 0.62f, c.glowTwo, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        paint.shader = null
    }
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
