package com.miiuuu.miuse.security

import android.content.DialogInterface
import android.graphics.Color
import android.graphics.Typeface
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.ui.components.MiuseIcon
import com.miiuuu.miuse.ui.components.MiuseIconView
import com.miiuuu.miuse.ui.components.MotionKit
import com.miiuuu.miuse.ui.components.UiKit
import com.miiuuu.miuse.ui.theme.AuroraBackgroundView
import com.miiuuu.miuse.ui.theme.ThemeEngine

class AppLockActivity : AppCompatActivity() {

    private var enteredPin = ""
    private lateinit var dotsRow: LinearLayout
    private lateinit var statusTv: TextView
    private var cancelSig: CancellationSignal? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        if (AppStore.getSettings(this).appLockBiometricEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            triggerBiometricApi28()
        }
    }

    private fun buildUi() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        val root = FrameLayout(this)
        root.addView(AuroraBackgroundView(this))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((24 * d).toInt(), (48 * d).toInt(), (24 * d).toInt(), (32 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        ViewCompat.setOnApplyWindowInsetsListener(col) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding((24 * d).toInt(), sys.top + (24 * d).toInt(), (24 * d).toInt(), sys.bottom + (24 * d).toInt())
            insets
        }

        col.addView(FrameLayout(this).apply {
            background = ThemeEngine.glassCard(c, 22f, d)
            layoutParams = LinearLayout.LayoutParams((72 * d).toInt(), (72 * d).toInt()).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = (16 * d).toInt()
            }
            addView(MiuseIconView(this@AppLockActivity, MiuseIcon.LOCK, c.accent, strokeDp = 2.0f).apply {
                layoutParams = FrameLayout.LayoutParams((32 * d).toInt(), (32 * d).toInt()).apply { gravity = Gravity.CENTER }
            })
        })

        col.addView(TextView(this).apply {
            text = "MIUSE TERKUNCI"
            textSize = 20f
            letterSpacing = 0.16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(c.textPrimary)
            gravity = Gravity.CENTER
        })
        statusTv = TextView(this).apply {
            text = "Masukkan PIN atau gunakan sidik jari"
            textSize = 13f
            setTextColor(c.textSecondary)
            gravity = Gravity.CENTER
            setPadding(0, (6 * d).toInt(), 0, (22 * d).toInt())
        }
        col.addView(statusTv)

        dotsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (28 * d).toInt())
        }
        col.addView(dotsRow)
        renderDots()

        val keypad = GridLayout(this).apply {
            columnCount = 3
            rowCount = 4
            layoutParams = LinearLayout.LayoutParams((270 * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "BIO", "0", "DEL")
        keys.forEach { k ->
            val btn = FrameLayout(this).apply {
                background = ThemeEngine.glassCard(c, 32f, d)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = (74 * d).toInt()
                    height = (64 * d).toInt()
                    setMargins((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
                }
                isClickable = true
                UiKit.addPressAnimation(this)
                setOnClickListener {
                    UiKit.haptic(this)
                    when (k) {
                        "BIO" -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) triggerBiometricApi28()
                            else Toast.makeText(this@AppLockActivity, "Gunakan PIN untuk membuka Miuse.", Toast.LENGTH_SHORT).show()
                        }
                        "DEL" -> {
                            if (enteredPin.isNotEmpty()) {
                                enteredPin = enteredPin.dropLast(1)
                                renderDots()
                            }
                        }
                        else -> {
                            if (enteredPin.length < 6) {
                                enteredPin += k
                                renderDots()
                                checkEnteredPin()
                            }
                        }
                    }
                }
            }
            if (k == "BIO") {
                btn.addView(MiuseIconView(this, MiuseIcon.FINGERPRINT, c.accent, strokeDp = 1.9f).apply {
                    layoutParams = FrameLayout.LayoutParams((26 * d).toInt(), (26 * d).toInt()).apply { gravity = Gravity.CENTER }
                })
            } else {
                btn.addView(TextView(this).apply {
                    text = if (k == "DEL") "⌫" else k
                    textSize = if (k == "DEL") 19f else 22f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(c.textPrimary)
                    gravity = Gravity.CENTER
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                })
            }
            keypad.addView(btn)
        }
        col.addView(keypad)
        MotionKit.staggerChildren(col, stepDelayMs = 45L)
        root.addView(col)
        setContentView(root)
    }

    private fun renderDots() {
        val d = resources.displayMetrics.density
        val c = ThemeEngine.colors(this)
        dotsRow.removeAllViews()
        val count = maxOf(4, enteredPin.length)
        for (i in 0 until count) {
            val filled = i < enteredPin.length
            dotsRow.addView(View(this).apply {
                background = ThemeEngine.pillDrawable(
                    if (filled) c.accent else Color.TRANSPARENT,
                    if (filled) c.accent else c.textSecondary,
                    8f, d
                )
                layoutParams = LinearLayout.LayoutParams((14 * d).toInt(), (14 * d).toInt()).apply {
                    setMargins((7 * d).toInt(), 0, (7 * d).toInt(), 0)
                }
            })
        }
    }

    private fun checkEnteredPin() {
        if (AppLockManager.verifyPin(this, enteredPin)) {
            AppLockManager.markUnlocked()
            finish()
        } else if (enteredPin.length >= 6) {
            statusTv.text = "PIN salah, coba lagi"
            statusTv.setTextColor(Color.parseColor("#DC2626"))
            MotionKit.shake(dotsRow)
            enteredPin = ""
            renderDots()
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun triggerBiometricApi28() {
        try {
            cancelSig?.cancel()
            val sig = CancellationSignal()
            cancelSig = sig
            val exec = ContextCompat.getMainExecutor(this)
            val prompt = BiometricPrompt.Builder(this)
                .setTitle("Buka Kunci Miuse")
                .setSubtitle("Verifikasi identitas untuk mengakses semua akun")
                .setNegativeButton("Pakai PIN", exec, DialogInterface.OnClickListener { _, _ -> })
                .build()
            prompt.authenticate(sig, exec, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    AppLockManager.markUnlocked()
                    finish()
                }
                override fun onAuthenticationFailed() {
                    statusTv.text = "Sidik jari tidak cocok, coba lagi"
                }
            })
        } catch (_: Throwable) {
            statusTv.text = "Biometrik tidak tersedia — masukkan PIN"
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        moveTaskToBack(true)
    }

    override fun onDestroy() {
        try { cancelSig?.cancel() } catch (_: Throwable) {}
        super.onDestroy()
    }
}
