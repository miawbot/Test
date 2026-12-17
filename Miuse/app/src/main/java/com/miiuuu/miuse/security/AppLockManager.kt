package com.miiuuu.miuse.security

import android.content.Context
import android.content.Intent
import com.miiuuu.miuse.data.AppStore
import java.security.MessageDigest

object AppLockManager {
    @Volatile
    private var unlockedAtMs: Long = 0L

    private const val GRACE_MS = 45_000L

    fun hashPin(pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(("miuse_v3_salt_" + pin.trim()).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val stored = AppStore.getSettings(context).appLockPinHash
        return stored.isNotBlank() && stored == hashPin(pin)
    }

    fun markUnlocked() {
        unlockedAtMs = System.currentTimeMillis()
    }

    fun lockNow() {
        unlockedAtMs = 0L
    }

    fun isLockRequired(context: Context): Boolean {
        val s = AppStore.getSettings(context)
        if (!s.appLockEnabled || s.appLockPinHash.isBlank()) return false
        return (System.currentTimeMillis() - unlockedAtMs) > GRACE_MS
    }

    fun launchLockIfNeeded(context: Context): Boolean {
        if (!isLockRequired(context)) return false
        val i = Intent(context, AppLockActivity::class.java)
        context.startActivity(i)
        return true
    }
}
