package com.miiuuu.miuse.data

data class SlotAccount(
    val slotId: Int,
    val name: String,
    val url: String = "https://muse.ai",
    val isLoggedIn: Boolean = false,
    val isWarm: Boolean = false,
    val openCount: Int = 0,
    val weeklyTokenLeft: String = "—",
    val weeklyTokenPercent: Int = -1,
    val weeklyTokenUsedPercent: Int = -1,
    val weeklyTokenLimit: String = "100% Mingguan",
    val extraTokensLeft: String = "—",
    val planName: String = "—",
    val weeklyResetText: String = "—",
    val promptCountToday: Int = 0,
    val promptCountTotal: Int = 0,
    val lastPromptDay: String = "",
    val tokenSyncTs: Long = 0L,
    val lastBrowserUrl: String = "https://pr.social",
    val userAgentProfile: String = "mobile_android", // mobile_android | mobile_ios | desktop_chrome | custom
    val customUserAgent: String = "",
    val avatarUrl: String = "",
    val proxyHost: String = "",
    val proxyPort: Int = 0,
    val proxyUser: String = "",
    val proxyPass: String = "",
    val autoApproveEnabled: Boolean = true,
    val lastCookies: String = "",
    val lastActiveTs: Long = 0L,
    val lastHeartbeatTs: Long = 0L,
    val autoApproveCount: Int = 0,
    val email: String = "",
    val cardColorHex: String = "",
    val vmId: String = "",
    val accountTag: String = "muse", // muse | meta
    val savedMetaTs: Long = 0L
)

data class AppSettings(
    val language: String = "id",
    val layoutMode: String = "grid",
    val wallpaper: String = "none",
    val customWallpaperUri: String = "",
    val themePalette: String = "dora_sky", // dora_sky | carbon_ink | matcha_studio | sunset_paper
    val darkMode: Boolean = false,
    val hapticEnabled: Boolean = true,
    val keepSlotsAlive: Boolean = true,
    val notifyAccountMessage: Boolean = true,
    val defaultUrl: String = "https://muse.ai",
    val autoApproveMaster: Boolean = true,
    val autoApproveFullBypass: Boolean = true,
    val hardFencePaymentOtp: Boolean = false,
    val globalProxyEnabled: Boolean = false,
    val globalProxyHost: String = "",
    val globalProxyPort: Int = 0,
    val globalProxyUser: String = "",
    val globalProxyPass: String = "",
    val teamRelayEnabled: Boolean = true,
    val teamRelayMaxRounds: Int = 0, // 0 = Tanpa Batas (Unlimited ∞)
    val teamRelayDelaySec: Int = 2,
    val teamRelayShareContext: Boolean = true,
    val inAppBrowserAutoOpen: Boolean = true,
    val inAppBrowserDesktopMode: Boolean = false,
    val inAppBrowserAgentEnabled: Boolean = true,
    val inAppBrowserAgentMaxSteps: Int = 15,
    val inAppBrowserShowBadges: Boolean = true,
    // v3.0.0 Automation & Smart Rotation
    val autoWarmupEnabled: Boolean = false,
    val autoWarmupIntervalMin: Int = 10,
    val smartTokenRotationEnabled: Boolean = true,
    val tokenLowThresholdPercent: Int = 15,
    // v3.0.0 App Security Lock
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val appLockBiometricEnabled: Boolean = true,
    // v3.1.0 Visual Auto-Approve, Live Token HUD, Watchdog & Keep-Screen-On
    val autoApproveVisualHud: Boolean = true,
    val autoApproveCustomKeywords: String = "",
    val showTokenBadgeOnHandle: Boolean = true,
    val keepScreenOnActive: Boolean = false,
    val autoReloadOnError: Boolean = true,
    val showDoraemonMascot: Boolean = true,
    val privacyMaskEnabled: Boolean = false,
    val showNativeChatHeader: Boolean = true
)

data class ScheduledTask(
    val id: String,
    val title: String,
    val actionType: String = "CHAT_PROMPT", // CHAT_PROMPT | BROWSER_AGENT | TEAM_TALK
    val targetSlotId: Int = 0, // 0 = semua akun hangat / slot terbaik
    val payload: String = "",
    val browserUrl: String = "https://pr.social",
    val scheduleType: String = "DAILY_TIME", // DAILY_TIME | INTERVAL_MIN
    val hour: Int = 7,
    val minute: Int = 0,
    val intervalMinutes: Int = 60,
    val enabled: Boolean = true,
    val lastRunTs: Long = 0L,
    val lastResult: String = ""
)

data class PromptTemplate(
    val id: String,
    val title: String,
    val category: String = "Umum",
    val body: String,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class BrowserBookmark(
    val id: String,
    val title: String,
    val url: String
)

data class TeamMember(
    val roomId: String,
    val slotId: Int,
    val role: String = "Anggota Tim",
    val instruction: String = "",
    val enabled: Boolean = true,
    val addedAt: Long = System.currentTimeMillis()
)

data class DownloadEntry(
    val id: String,
    val slotId: Int,
    val slotName: String,
    val fileName: String,
    val url: String,
    val status: String,
    val reason: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class AutoApproveLog(
    val slotId: Int,
    val slotName: String,
    val labelClicked: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class MiuseTalkRoom(
    val id: String,
    val name: String,
    val division: String
)

data class MiuseTalkMessage(
    val id: String,
    val roomId: String,
    val sender: String,
    val text: String,
    val type: String = "text",
    val timestamp: Long = System.currentTimeMillis(),
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Int> = emptyMap(),
    val approvalStatus: String = "APPROVED_AUTO",
    val skillTitle: String = "",
    val skillPayload: String = "",
    val isStreaming: Boolean = false
)

data class ContentStockItem(
    val id: String,
    val title: String,
    val division: String,
    val assignee: String,
    val status: String,
    val updatedAt: Long = System.currentTimeMillis()
)

data class SkillItem(
    val id: String,
    val title: String,
    val division: String,
    val author: String,
    val payload: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class BroadcastStatus(
    val slotId: Int,
    val state: String,
    val detail: String = ""
)

data class RelayTurnResult(
    val nextSlotId: Int,
    val nextSlotName: String,
    val nextRole: String,
    val nextInstruction: String,
    val roundNumber: Int,
    val maxRounds: Int,
    val delayMs: Long,
    val isNextWarm: Boolean = true
)
