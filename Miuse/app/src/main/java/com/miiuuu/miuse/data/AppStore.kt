package com.miiuuu.miuse.data

import android.app.ActivityManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

object AppStore {
    private const val FILE_SETTINGS = "miuse_settings.json"
    private const val FILE_SLOTS = "miuse_slots.json"
    private const val FILE_STATS = "miuse_stats.json"
    private const val FILE_DOWNLOADS = "miuse_downloads.json"
    private const val FILE_APPROVE_LOGS = "miuse_approve_logs.json"
    private const val FILE_MIUSETALK = "miuse_talk.json"
    private const val FILE_BROADCAST = "miuse_broadcast.json"
    private const val FILE_RELAY = "miuse_relay.json"
    private const val FILE_SCHEDULES = "miuse_schedules.json"
    private const val FILE_PROMPTS = "miuse_prompts.json"
    private const val FILE_BOOKMARKS = "miuse_bookmarks.json"
    private const val FILE_NOTES = "miuse_notes.json"

    const val MAX_SLOTS = 12

    @Synchronized
    private fun readJsonObject(context: Context, name: String): JSONObject {
        val f = File(context.filesDir, name)
        if (!f.exists()) return JSONObject()
        return try {
            JSONObject(f.readText(Charsets.UTF_8))
        } catch (_: Throwable) {
            JSONObject()
        }
    }

    @Synchronized
    private fun writeJsonObject(context: Context, name: String, obj: JSONObject) {
        try {
            val tmp = File(context.filesDir, "$name.tmp")
            val dest = File(context.filesDir, name)
            tmp.writeText(obj.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(dest)) {
                dest.writeText(obj.toString(), Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Throwable) {}
    }

    fun formatRelativeTime(ts: Long, isEn: Boolean = false): String {
        if (ts <= 0L) return if (isEn) "Never used" else "Belum dipakai"
        val diff = System.currentTimeMillis() - ts
        if (diff < 60_000L) return if (isEn) "Just now" else "Baru saja"
        val mins = diff / 60_000L
        if (mins < 60L) return if (isEn) "${mins}m ago" else "$mins mnt lalu"
        val hrs = mins / 60L
        if (hrs < 24L) return if (isEn) "${hrs}h ago" else "$hrs jam lalu"
        val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
        return fmt.format(Date(ts))
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun todayDowIndex(): Int {
        val cal = Calendar.getInstance()
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun getSettings(context: Context): AppSettings {
        val o = readJsonObject(context, FILE_SETTINGS)
        return AppSettings(
            language = o.optString("language", "id"),
            layoutMode = o.optString("layoutMode", "grid"),
            wallpaper = o.optString("wallpaper", "none"),
            customWallpaperUri = o.optString("customWallpaperUri", ""),
            themePalette = o.optString("themePalette", "dora_sky"),
            darkMode = o.optBoolean("darkMode", false),
            hapticEnabled = o.optBoolean("hapticEnabled", true),
            keepSlotsAlive = o.optBoolean("keepSlotsAlive", true),
            notifyAccountMessage = o.optBoolean("notifyAccountMessage", true),
            defaultUrl = o.optString("defaultUrl", "https://muse.ai"),
            autoApproveMaster = o.optBoolean("autoApproveMaster", true),
            autoApproveFullBypass = o.optBoolean("autoApproveFullBypass", true),
            hardFencePaymentOtp = o.optBoolean("hardFencePaymentOtp", false),
            globalProxyEnabled = o.optBoolean("globalProxyEnabled", false),
            globalProxyHost = o.optString("globalProxyHost", ""),
            globalProxyPort = o.optInt("globalProxyPort", 0),
            globalProxyUser = o.optString("globalProxyUser", ""),
            globalProxyPass = o.optString("globalProxyPass", ""),
            teamRelayEnabled = o.optBoolean("teamRelayEnabled", true),
            teamRelayMaxRounds = o.optInt("teamRelayMaxRounds", 0),
            teamRelayDelaySec = o.optInt("teamRelayDelaySec", 2),
            teamRelayShareContext = o.optBoolean("teamRelayShareContext", true),
            inAppBrowserAutoOpen = o.optBoolean("inAppBrowserAutoOpen", true),
            inAppBrowserDesktopMode = o.optBoolean("inAppBrowserDesktopMode", false),
            inAppBrowserAgentEnabled = o.optBoolean("inAppBrowserAgentEnabled", true),
            inAppBrowserAgentMaxSteps = o.optInt("inAppBrowserAgentMaxSteps", 15),
            inAppBrowserShowBadges = o.optBoolean("inAppBrowserShowBadges", true),
            autoWarmupEnabled = o.optBoolean("autoWarmupEnabled", false),
            autoWarmupIntervalMin = o.optInt("autoWarmupIntervalMin", 10),
            smartTokenRotationEnabled = o.optBoolean("smartTokenRotationEnabled", true),
            tokenLowThresholdPercent = o.optInt("tokenLowThresholdPercent", 15),
            appLockEnabled = o.optBoolean("appLockEnabled", false),
            appLockPinHash = o.optString("appLockPinHash", ""),
            appLockBiometricEnabled = o.optBoolean("appLockBiometricEnabled", true),
            autoApproveVisualHud = o.optBoolean("autoApproveVisualHud", true),
            autoApproveCustomKeywords = o.optString("autoApproveCustomKeywords", ""),
            showTokenBadgeOnHandle = o.optBoolean("showTokenBadgeOnHandle", true),
            keepScreenOnActive = o.optBoolean("keepScreenOnActive", false),
            autoReloadOnError = o.optBoolean("autoReloadOnError", true),
            showDoraemonMascot = o.optBoolean("showDoraemonMascot", true)
        )
    }

    fun saveSettings(context: Context, s: AppSettings) {
        val o = JSONObject().apply {
            put("language", s.language)
            put("layoutMode", s.layoutMode)
            put("wallpaper", s.wallpaper)
            put("customWallpaperUri", s.customWallpaperUri)
            put("themePalette", s.themePalette)
            put("darkMode", s.darkMode)
            put("hapticEnabled", s.hapticEnabled)
            put("keepSlotsAlive", s.keepSlotsAlive)
            put("notifyAccountMessage", s.notifyAccountMessage)
            put("defaultUrl", s.defaultUrl)
            put("autoApproveMaster", s.autoApproveMaster)
            put("autoApproveFullBypass", s.autoApproveFullBypass)
            put("hardFencePaymentOtp", s.hardFencePaymentOtp)
            put("globalProxyEnabled", s.globalProxyEnabled)
            put("globalProxyHost", s.globalProxyHost)
            put("globalProxyPort", s.globalProxyPort)
            put("globalProxyUser", s.globalProxyUser)
            put("globalProxyPass", s.globalProxyPass)
            put("teamRelayEnabled", s.teamRelayEnabled)
            put("teamRelayMaxRounds", s.teamRelayMaxRounds)
            put("teamRelayDelaySec", s.teamRelayDelaySec)
            put("teamRelayShareContext", s.teamRelayShareContext)
            put("inAppBrowserAutoOpen", s.inAppBrowserAutoOpen)
            put("inAppBrowserDesktopMode", s.inAppBrowserDesktopMode)
            put("inAppBrowserAgentEnabled", s.inAppBrowserAgentEnabled)
            put("inAppBrowserAgentMaxSteps", s.inAppBrowserAgentMaxSteps)
            put("inAppBrowserShowBadges", s.inAppBrowserShowBadges)
            put("autoWarmupEnabled", s.autoWarmupEnabled)
            put("autoWarmupIntervalMin", s.autoWarmupIntervalMin)
            put("smartTokenRotationEnabled", s.smartTokenRotationEnabled)
            put("tokenLowThresholdPercent", s.tokenLowThresholdPercent)
            put("appLockEnabled", s.appLockEnabled)
            put("appLockPinHash", s.appLockPinHash)
            put("appLockBiometricEnabled", s.appLockBiometricEnabled)
            put("autoApproveVisualHud", s.autoApproveVisualHud)
            put("autoApproveCustomKeywords", s.autoApproveCustomKeywords)
            put("showTokenBadgeOnHandle", s.showTokenBadgeOnHandle)
            put("keepScreenOnActive", s.keepScreenOnActive)
            put("autoReloadOnError", s.autoReloadOnError)
            put("showDoraemonMascot", s.showDoraemonMascot)
        }
        writeJsonObject(context, FILE_SETTINGS, o)
    }

    fun getSlots(context: Context): MutableList<SlotAccount> {
        val root = readJsonObject(context, FILE_SLOTS)
        val arr = root.optJSONArray("slots") ?: return mutableListOf()
        val list = mutableListOf<SlotAccount>()
        val today = todayKey()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val lastDay = o.optString("lastPromptDay", "")
            val pToday = if (lastDay == today) o.optInt("promptCountToday", 0) else 0
            val leftPct = o.optInt("weeklyTokenPercent", -1)
            val usedPct = o.optInt("weeklyTokenUsedPercent", if (leftPct in 0..100) 100 - leftPct else -1)
            list.add(
                SlotAccount(
                    slotId = o.optInt("slotId", i + 1),
                    name = o.optString("name", "Akun ${i + 1}"),
                    url = o.optString("url", "https://muse.ai"),
                    isLoggedIn = o.optBoolean("isLoggedIn", false),
                    isWarm = o.optBoolean("isWarm", false),
                    openCount = o.optInt("openCount", 0),
                    weeklyTokenLeft = o.optString("weeklyTokenLeft", "—"),
                    weeklyTokenPercent = leftPct,
                    weeklyTokenUsedPercent = usedPct,
                    weeklyTokenLimit = o.optString("weeklyTokenLimit", "100% Mingguan"),
                    extraTokensLeft = o.optString("extraTokensLeft", "—"),
                    planName = o.optString("planName", "—"),
                    weeklyResetText = o.optString("weeklyResetText", "—"),
                    promptCountToday = pToday,
                    promptCountTotal = o.optInt("promptCountTotal", 0),
                    lastPromptDay = lastDay,
                    tokenSyncTs = o.optLong("tokenSyncTs", 0L),
                    lastBrowserUrl = o.optString("lastBrowserUrl", "https://pr.social"),
                    userAgentProfile = o.optString("userAgentProfile", "mobile_android"),
                    customUserAgent = o.optString("customUserAgent", ""),
                    avatarUrl = o.optString("avatarUrl", ""),
                    proxyHost = o.optString("proxyHost", ""),
                    proxyPort = o.optInt("proxyPort", 0),
                    proxyUser = o.optString("proxyUser", ""),
                    proxyPass = o.optString("proxyPass", ""),
                    autoApproveEnabled = o.optBoolean("autoApproveEnabled", true),
                    lastCookies = o.optString("lastCookies", ""),
                    lastActiveTs = o.optLong("lastActiveTs", 0L),
                    lastHeartbeatTs = o.optLong("lastHeartbeatTs", 0L),
                    autoApproveCount = o.optInt("autoApproveCount", 0)
                )
            )
        }
        return list.sortedBy { it.slotId }.toMutableList()
    }

    fun saveSlots(context: Context, list: List<SlotAccount>) {
        val arr = JSONArray()
        for (s in list.sortedBy { it.slotId }) {
            arr.put(JSONObject().apply {
                put("slotId", s.slotId)
                put("name", s.name)
                put("url", s.url)
                put("isLoggedIn", s.isLoggedIn)
                put("isWarm", s.isWarm)
                put("openCount", s.openCount)
                put("weeklyTokenLeft", s.weeklyTokenLeft)
                put("weeklyTokenPercent", s.weeklyTokenPercent)
                put("weeklyTokenUsedPercent", s.weeklyTokenUsedPercent)
                put("weeklyTokenLimit", s.weeklyTokenLimit)
                put("extraTokensLeft", s.extraTokensLeft)
                put("planName", s.planName)
                put("weeklyResetText", s.weeklyResetText)
                put("promptCountToday", s.promptCountToday)
                put("promptCountTotal", s.promptCountTotal)
                put("lastPromptDay", s.lastPromptDay)
                put("tokenSyncTs", s.tokenSyncTs)
                put("lastBrowserUrl", s.lastBrowserUrl)
                put("userAgentProfile", s.userAgentProfile)
                put("customUserAgent", s.customUserAgent)
                put("avatarUrl", s.avatarUrl)
                put("proxyHost", s.proxyHost)
                put("proxyPort", s.proxyPort)
                put("proxyUser", s.proxyUser)
                put("proxyPass", s.proxyPass)
                put("autoApproveEnabled", s.autoApproveEnabled)
                put("lastCookies", s.lastCookies)
                put("lastActiveTs", s.lastActiveTs)
                put("lastHeartbeatTs", s.lastHeartbeatTs)
                put("autoApproveCount", s.autoApproveCount)
            })
        }
        writeJsonObject(context, FILE_SLOTS, JSONObject().put("slots", arr))
    }

    fun getSlot(context: Context, slotId: Int): SlotAccount? =
        getSlots(context).firstOrNull { it.slotId == slotId }

    fun updateSlot(context: Context, slotId: Int, transform: (SlotAccount) -> SlotAccount) {
        val list = getSlots(context)
        val idx = list.indexOfFirst { it.slotId == slotId }
        if (idx >= 0) {
            list[idx] = transform(list[idx])
            saveSlots(context, list)
        }
    }

    val CARD_COLORS: List<Pair<String, String>> = listOf(
        "#0088E8" to "Cerulean",
        "#0EA5E9" to "Sky",
        "#2563EB" to "Cobalt",
        "#4F46E5" to "Indigo",
        "#7C3AED" to "Violet",
        "#9333EA" to "Amethyst",
        "#DB2777" to "Rose",
        "#E11D48" to "Crimson",
        "#EA580C" to "Tangerine",
        "#D97706" to "Amber",
        "#059669" to "Emerald",
        "#0D9488" to "Teal",
        "#16A34A" to "Leaf",
        "#0F172A" to "Slate Ink",
        "#334155" to "Graphite",
        "#475569" to "Steel"
    )

    fun maskDisplayName(raw: String, enabled: Boolean): String {
        if (!enabled || raw.length <= 2) return raw
        return raw.first() + "*".repeat((raw.length - 2).coerceIn(3, 8)) + raw.last()
    }

    fun maskEmail(raw: String, enabled: Boolean): String {
        if (!enabled || raw.isBlank()) return raw
        val at = raw.indexOf('@')
        if (at <= 1) return "****$raw"
        val user = raw.substring(0, at)
        val domain = raw.substring(at)
        val maskedUser = user.first() + "*".repeat((user.length - 1).coerceIn(3, 7))
        return maskedUser + domain
    }

    fun addNewSlot(
        context: Context,
        customName: String = "",
        customUrl: String = "",
        email: String = "",
        cardColorHex: String = "",
        accountTag: String = "muse",
        vmId: String = "",
        initialCookies: String = ""
    ): SlotAccount {
        val list = getSlots(context)
        val used = list.map { it.slotId }.toSet()
        var nextId = 1
        while (nextId in used) nextId++
        val settings = getSettings(context)
        val pickedColor = cardColorHex.ifBlank { CARD_COLORS[(nextId - 1) % CARD_COLORS.size].first }
        val slot = SlotAccount(
            slotId = nextId,
            name = customName.ifBlank { "Akun $nextId" },
            url = customUrl.ifBlank { settings.defaultUrl },
            email = email.trim(),
            cardColorHex = pickedColor,
            accountTag = accountTag.ifBlank { "muse" },
            vmId = vmId.trim(),
            lastCookies = initialCookies,
            isLoggedIn = initialCookies.isNotBlank(),
            autoApproveEnabled = true
        )
        list.add(slot)
        saveSlots(context, list)
        return slot
    }

    fun deleteSlot(context: Context, slotId: Int) {
        val list = getSlots(context).filterNot { it.slotId == slotId }
        saveSlots(context, list)
    }

    fun recordSessionOpen(context: Context, slotId: Int) {
        updateSlot(context, slotId) {
            it.copy(openCount = it.openCount + 1, isWarm = true, lastActiveTs = System.currentTimeMillis())
        }
        val o = readJsonObject(context, FILE_STATS)
        val dow = todayDowIndex()
        val arr = o.optJSONArray("days") ?: JSONArray(listOf(0, 0, 0, 0, 0, 0, 0))
        while (arr.length() < 7) arr.put(0)
        arr.put(dow, arr.optInt(dow, 0) + 1)
        o.put("days", arr)
        o.put("totalOpens", o.optInt("totalOpens", 0) + 1)
        writeJsonObject(context, FILE_STATS, o)
    }

    fun recordPromptActivity(context: Context, slotId: Int) {
        val today = todayKey()
        updateSlot(context, slotId) {
            val todayCount = if (it.lastPromptDay == today) it.promptCountToday + 1 else 1
            it.copy(
                promptCountToday = todayCount,
                promptCountTotal = it.promptCountTotal + 1,
                lastPromptDay = today,
                lastActiveTs = System.currentTimeMillis()
            )
        }
        val o = readJsonObject(context, FILE_STATS)
        val dow = todayDowIndex()
        val pArr = o.optJSONArray("promptDays") ?: JSONArray(listOf(0, 0, 0, 0, 0, 0, 0))
        while (pArr.length() < 7) pArr.put(0)
        pArr.put(dow, pArr.optInt(dow, 0) + 1)
        o.put("promptDays", pArr)
        o.put("totalPrompts", o.optInt("totalPrompts", 0) + 1)
        writeJsonObject(context, FILE_STATS, o)
    }

    fun getWeeklyStats(context: Context): IntArray {
        val o = readJsonObject(context, FILE_STATS)
        val arr = o.optJSONArray("days")
        return IntArray(7) { idx -> arr?.optInt(idx, 0) ?: 0 }
    }

    fun getWeeklyPromptStats(context: Context): IntArray {
        val o = readJsonObject(context, FILE_STATS)
        val arr = o.optJSONArray("promptDays")
        return IntArray(7) { idx -> arr?.optInt(idx, 0) ?: 0 }
    }

    fun getTotalOpens(context: Context): Int =
        readJsonObject(context, FILE_STATS).optInt("totalOpens", 0)

    fun getTotalPrompts(context: Context): Int =
        readJsonObject(context, FILE_STATS).optInt("totalPrompts", 0)

    fun addDownloadLog(context: Context, entry: DownloadEntry) {
        val o = readJsonObject(context, FILE_DOWNLOADS)
        val arr = o.optJSONArray("items") ?: JSONArray()
        arr.put(JSONObject().apply {
            put("id", entry.id)
            put("slotId", entry.slotId)
            put("slotName", entry.slotName)
            put("fileName", entry.fileName)
            put("url", entry.url)
            put("status", entry.status)
            put("reason", entry.reason)
            put("timestamp", entry.timestamp)
        })
        writeJsonObject(context, FILE_DOWNLOADS, JSONObject().put("items", arr))
    }

    fun getDownloadLogs(context: Context): List<DownloadEntry> {
        val arr = readJsonObject(context, FILE_DOWNLOADS).optJSONArray("items") ?: return emptyList()
        val list = mutableListOf<DownloadEntry>()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                DownloadEntry(
                    id = o.optString("id"),
                    slotId = o.optInt("slotId"),
                    slotName = o.optString("slotName"),
                    fileName = o.optString("fileName"),
                    url = o.optString("url"),
                    status = o.optString("status"),
                    reason = o.optString("reason"),
                    timestamp = o.optLong("timestamp")
                )
            )
        }
        return list
    }

    fun clearAutoApproveLogs(context: Context) {
        writeJsonObject(context, FILE_APPROVE_LOGS, JSONObject().put("logs", JSONArray()))
    }

    fun getQuickNote(context: Context): String =
        readJsonObject(context, FILE_NOTES).optString("text", "")

    fun saveQuickNote(context: Context, text: String) {
        writeJsonObject(context, FILE_NOTES, JSONObject().put("text", text).put("updatedAt", System.currentTimeMillis()))
    }

    fun addAutoApproveLog(context: Context, log: AutoApproveLog) {
        updateSlot(context, log.slotId) { it.copy(autoApproveCount = it.autoApproveCount + 1) }
        val o = readJsonObject(context, FILE_APPROVE_LOGS)
        val arr = o.optJSONArray("logs") ?: JSONArray()
        arr.put(JSONObject().apply {
            put("slotId", log.slotId)
            put("slotName", log.slotName)
            put("labelClicked", log.labelClicked)
            put("timestamp", log.timestamp)
        })
        val trimmed = JSONArray()
        val start = maxOf(0, arr.length() - 100)
        for (i in start until arr.length()) trimmed.put(arr.get(i))
        writeJsonObject(context, FILE_APPROVE_LOGS, JSONObject().put("logs", trimmed))
    }

    fun getAutoApproveLogs(context: Context): List<AutoApproveLog> {
        val arr = readJsonObject(context, FILE_APPROVE_LOGS).optJSONArray("logs") ?: return emptyList()
        val out = mutableListOf<AutoApproveLog>()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(AutoApproveLog(o.optInt("slotId"), o.optString("slotName"), o.optString("labelClicked"), o.optLong("timestamp")))
        }
        return out
    }

    fun setBroadcastStatus(context: Context, slotId: Int, state: String, detail: String = "") {
        val o = readJsonObject(context, FILE_BROADCAST)
        o.put("slot_$slotId", JSONObject().put("state", state).put("detail", detail).put("ts", System.currentTimeMillis()))
        writeJsonObject(context, FILE_BROADCAST, o)
    }

    fun getBroadcastStatus(context: Context, slotId: Int): BroadcastStatus {
        val o = readJsonObject(context, FILE_BROADCAST).optJSONObject("slot_$slotId")
            ?: return BroadcastStatus(slotId, "IDLE", "")
        return BroadcastStatus(slotId, o.optString("state", "IDLE"), o.optString("detail", ""))
    }

    fun resetBroadcastStatuses(context: Context) {
        writeJsonObject(context, FILE_BROADCAST, JSONObject())
    }

    private fun ensureMiuseTalkRoot(context: Context): JSONObject {
        val o = readJsonObject(context, FILE_MIUSETALK)
        if (!o.has("rooms")) {
            val rooms = JSONArray().apply {
                put(JSONObject().put("id", "general").put("name", "Semua Miuse").put("division", "Tim Utama"))
                put(JSONObject().put("id", "konten").put("name", "Divisi Konten").put("division", "Konten"))
                put(JSONObject().put("id", "kerja").put("name", "Divisi Tugas").put("division", "Tugas"))
                put(JSONObject().put("id", "riset").put("name", "Divisi Riset").put("division", "Riset"))
            }
            val msgs = JSONArray().apply {
                put(JSONObject().apply {
                    put("id", UUID.randomUUID().toString())
                    put("roomId", "general")
                    put("sender", "Sistem Miuse")
                    put("text", "Chat Tim aktif langsung di perangkat! Kirim pesan untuk diskusi saling balas antar akun hangat, atau sebut @nama untuk chat ke 1 akun tertentu.")
                    put("type", "text")
                    put("timestamp", System.currentTimeMillis())
                })
            }
            o.put("rooms", rooms)
            o.put("messages", msgs)
            o.put("stock", JSONArray())
            o.put("skills", JSONArray())
            writeJsonObject(context, FILE_MIUSETALK, o)
        }
        return o
    }

    fun getMiuseTalkRooms(context: Context): List<MiuseTalkRoom> {
        val arr = ensureMiuseTalkRoot(context).optJSONArray("rooms") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val r = arr.optJSONObject(i) ?: return@mapNotNull null
            MiuseTalkRoom(r.optString("id"), r.optString("name"), r.optString("division"))
        }
    }

    fun addMiuseTalkRoom(context: Context, name: String, division: String) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("rooms") ?: JSONArray()
        arr.put(JSONObject().put("id", "room_${System.currentTimeMillis()}").put("name", name).put("division", division))
        root.put("rooms", arr)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun getMiuseTalkMessages(context: Context, roomId: String): List<MiuseTalkMessage> {
        val arr = ensureMiuseTalkRoot(context).optJSONArray("messages") ?: return emptyList()
        val out = mutableListOf<MiuseTalkMessage>()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            if (m.optString("roomId") != roomId) continue
            val opts = mutableListOf<String>()
            val oa = m.optJSONArray("pollOptions")
            if (oa != null) for (k in 0 until oa.length()) opts.add(oa.optString(k))
            val votes = mutableMapOf<String, Int>()
            val vo = m.optJSONObject("pollVotes")
            if (vo != null) {
                val keys = vo.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    votes[key] = vo.optInt(key, 0)
                }
            }
            out.add(
                MiuseTalkMessage(
                    id = m.optString("id"),
                    roomId = m.optString("roomId"),
                    sender = m.optString("sender"),
                    text = m.optString("text"),
                    type = m.optString("type", "text"),
                    timestamp = m.optLong("timestamp"),
                    pollOptions = opts,
                    pollVotes = votes,
                    approvalStatus = m.optString("approvalStatus", "APPROVED_AUTO"),
                    skillTitle = m.optString("skillTitle", ""),
                    skillPayload = m.optString("skillPayload", ""),
                    isStreaming = m.optBoolean("isStreaming", false)
                )
            )
        }
        return out
    }


    /**
     * Checks actual running Android OS processes (:slot1..:slot12) and recent heartbeats
     * so tab switching and Miuse Talk ALWAYS show true real-time warm status.
     */
    @Synchronized
    fun syncLiveWarmStates(context: Context): List<SlotAccount> {
        val slots = getSlots(context)
        if (slots.isEmpty()) return slots
        val aliveSlotIds = mutableSetOf<Int>()
        var poolAlive = false
        try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val procs = am?.runningAppProcesses.orEmpty()
            val prefix = "${context.packageName}:slot"
            for (p in procs) {
                val pname = p.processName ?: continue
                if (pname == "${context.packageName}:slot_pool") {
                    poolAlive = true
                } else if (pname.startsWith(prefix)) {
                    val num = pname.removePrefix(prefix).toIntOrNull()
                    if (num != null) aliveSlotIds.add(num)
                }
            }
        } catch (_: Throwable) {}

        val now = System.currentTimeMillis()
        var changed = false
        val updated = slots.map { slot ->
            val hbFresh = slot.lastHeartbeatTs > 0L && (now - slot.lastHeartbeatTs) < 25_000L
            val actuallyWarm = when {
                slot.slotId > 12 -> poolAlive && hbFresh
                aliveSlotIds.isNotEmpty() -> (slot.slotId in aliveSlotIds)
                else -> slot.isWarm && hbFresh
            }
            if (actuallyWarm != slot.isWarm) {
                changed = true
                slot.copy(isWarm = actuallyWarm)
            } else slot
        }
        if (changed) saveSlots(context, updated)
        return updated
    }

    fun recordSlotHeartbeat(context: Context, slotId: Int) {
        updateSlot(context, slotId) {
            it.copy(isWarm = true, lastHeartbeatTs = System.currentTimeMillis())
        }
    }

    @Synchronized
    fun hasRecentDuplicateMessage(context: Context, roomId: String, sender: String, text: String, excludeId: String = ""): Boolean {
        val norm = text.replace(Regex("\\s+"), " ").trim().lowercase()
        if (norm.length < 2) return true
        val recent = getMiuseTalkMessages(context, roomId).takeLast(25)
        return recent.any { m ->
            m.id != excludeId &&
                m.sender == sender &&
                m.text.replace(Regex("\\s+"), " ").trim().lowercase() == norm
        }
    }

    @Synchronized
    fun upsertMiuseTalkMessage(context: Context, msg: MiuseTalkMessage) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("messages") ?: JSONArray()
        val vo = JSONObject()
        msg.pollVotes.forEach { (k, v) -> vo.put(k, v) }
        val newObj = JSONObject().apply {
            put("id", msg.id)
            put("roomId", msg.roomId)
            put("sender", msg.sender)
            put("text", msg.text)
            put("type", msg.type)
            put("timestamp", msg.timestamp)
            put("pollOptions", JSONArray(msg.pollOptions))
            put("pollVotes", vo)
            put("approvalStatus", msg.approvalStatus)
            put("skillTitle", msg.skillTitle)
            put("skillPayload", msg.skillPayload)
            put("isStreaming", msg.isStreaming)
        }
        var replaced = false
        for (i in arr.length() - 1 downTo 0) {
            val cur = arr.optJSONObject(i) ?: continue
            if (cur.optString("id") == msg.id) {
                // Preserve original timestamp when streaming updates arrive
                newObj.put("timestamp", cur.optLong("timestamp", msg.timestamp))
                arr.put(i, newObj)
                replaced = true
                break
            }
        }
        if (!replaced) arr.put(newObj)
        root.put("messages", arr)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun addMiuseTalkMessage(context: Context, msg: MiuseTalkMessage) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("messages") ?: JSONArray()
        val vo = JSONObject()
        msg.pollVotes.forEach { (k, v) -> vo.put(k, v) }
        arr.put(JSONObject().apply {
            put("id", msg.id)
            put("roomId", msg.roomId)
            put("sender", msg.sender)
            put("text", msg.text)
            put("type", msg.type)
            put("timestamp", msg.timestamp)
            put("pollOptions", JSONArray(msg.pollOptions))
            put("pollVotes", vo)
            put("approvalStatus", msg.approvalStatus)
            put("skillTitle", msg.skillTitle)
            put("skillPayload", msg.skillPayload)
            put("isStreaming", msg.isStreaming)
        })
        root.put("messages", arr)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun clearRoomMessages(context: Context, roomId: String) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("messages") ?: return
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            if (m.optString("roomId") != roomId) kept.put(m)
        }
        root.put("messages", kept)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun votePoll(context: Context, msgId: String, option: String) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("messages") ?: return
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            if (m.optString("id") == msgId) {
                val vo = m.optJSONObject("pollVotes") ?: JSONObject()
                vo.put(option, vo.optInt(option, 0) + 1)
                m.put("pollVotes", vo)
                break
            }
        }
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun updateApprovalStatus(context: Context, msgId: String, status: String) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("messages") ?: return
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            if (m.optString("id") == msgId) {
                m.put("approvalStatus", status)
                break
            }
        }
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun getContentStock(context: Context): List<ContentStockItem> {
        val arr = ensureMiuseTalkRoot(context).optJSONArray("stock") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ContentStockItem(
                id = o.optString("id"),
                title = o.optString("title"),
                division = o.optString("division"),
                assignee = o.optString("assignee"),
                status = o.optString("status", "DISETUJUI"),
                updatedAt = o.optLong("updatedAt")
            )
        }.reversed()
    }

    fun addContentStock(context: Context, item: ContentStockItem) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("stock") ?: JSONArray()
        arr.put(JSONObject().apply {
            put("id", item.id)
            put("title", item.title)
            put("division", item.division)
            put("assignee", item.assignee)
            put("status", item.status)
            put("updatedAt", item.updatedAt)
        })
        root.put("stock", arr)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun advanceContentStock(context: Context, id: String) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("stock") ?: return
        val order = listOf("MENUNGGU_ACC", "DISETUJUI", "DIJADWALKAN", "SUDAH_TAYANG")
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == id) {
                val cur = o.optString("status", "MENUNGGU_ACC")
                val nextIdx = (order.indexOf(cur) + 1).coerceAtMost(order.lastIndex)
                o.put("status", order[nextIdx])
                o.put("updatedAt", System.currentTimeMillis())
                break
            }
        }
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun getSkills(context: Context): List<SkillItem> {
        val arr = ensureMiuseTalkRoot(context).optJSONArray("skills") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            SkillItem(
                id = o.optString("id"),
                title = o.optString("title"),
                division = o.optString("division"),
                author = o.optString("author"),
                payload = o.optString("payload"),
                createdAt = o.optLong("createdAt")
            )
        }.reversed()
    }

    fun addSkill(context: Context, skill: SkillItem) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("skills") ?: JSONArray()
        arr.put(JSONObject().apply {
            put("id", skill.id)
            put("title", skill.title)
            put("division", skill.division)
            put("author", skill.author)
            put("payload", skill.payload)
            put("createdAt", skill.createdAt)
        })
        root.put("skills", arr)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun getTeamActivityLeaderboard(context: Context): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        val root = ensureMiuseTalkRoot(context)
        val msgs = root.optJSONArray("messages")
        if (msgs != null) {
            for (i in 0 until msgs.length()) {
                val sender = msgs.optJSONObject(i)?.optString("sender").orEmpty()
                if (sender.isNotBlank() && sender != "Sistem Miuse") {
                    counts[sender] = (counts[sender] ?: 0) + 1
                }
            }
        }
        getSlots(context).forEach { slot ->
            counts[slot.name] = (counts[slot.name] ?: 0) + slot.openCount + slot.promptCountTotal
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    // ==================== TEAM MEMBERS (PANEL ANGGOTA) ====================
    fun getRoomMembers(context: Context, roomId: String): List<TeamMember> {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("members") ?: return emptyList()
        val out = mutableListOf<TeamMember>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("roomId") != roomId) continue
            out.add(
                TeamMember(
                    roomId = roomId,
                    slotId = o.optInt("slotId"),
                    role = o.optString("role", "Anggota Tim"),
                    instruction = o.optString("instruction", ""),
                    enabled = o.optBoolean("enabled", true),
                    addedAt = o.optLong("addedAt", 0L)
                )
            )
        }
        return out
    }

    fun upsertRoomMember(context: Context, member: TeamMember) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("members") ?: JSONArray()
        val updated = JSONArray()
        var found = false
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("roomId") == member.roomId && o.optInt("slotId") == member.slotId) {
                updated.put(JSONObject().apply {
                    put("roomId", member.roomId)
                    put("slotId", member.slotId)
                    put("role", member.role)
                    put("instruction", member.instruction)
                    put("enabled", member.enabled)
                    put("addedAt", member.addedAt)
                })
                found = true
            } else {
                updated.put(o)
            }
        }
        if (!found) {
            updated.put(JSONObject().apply {
                put("roomId", member.roomId)
                put("slotId", member.slotId)
                put("role", member.role)
                put("instruction", member.instruction)
                put("enabled", member.enabled)
                put("addedAt", member.addedAt)
            })
        }
        root.put("members", updated)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun toggleRoomMember(context: Context, roomId: String, slotId: Int, enabled: Boolean) {
        val existing = getRoomMembers(context, roomId).firstOrNull { it.slotId == slotId } ?: return
        upsertRoomMember(context, existing.copy(enabled = enabled))
    }

    fun removeRoomMember(context: Context, roomId: String, slotId: Int) {
        val root = ensureMiuseTalkRoot(context)
        val arr = root.optJSONArray("members") ?: return
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (!(o.optString("roomId") == roomId && o.optInt("slotId") == slotId)) {
                kept.put(o)
            }
        }
        root.put("members", kept)
        writeJsonObject(context, FILE_MIUSETALK, root)
    }

    fun addAllSlotsToRoom(context: Context, roomId: String): Int {
        val slots = getSlots(context)
        val existingIds = getRoomMembers(context, roomId).map { it.slotId }.toSet()
        val defaultRoles = listOf(
            "Riset & Strategi" to "Cari ide, susun kerangka rencana, lalu oper ke rekan untuk dieksekusi.",
            "Eksekutor" to "Kerjakan draft/aksi secara konkret dari rencana tim lalu minta review.",
            "Reviewer & QA" to "Cek kekurangan/celah, beri revisi singkat, lalu oper balik bila perlu perbaikan.",
            "Koordinator" to "Jaga alur kerja sama tetap fokus, rangkum progres, dan bagi langkah berikutnya."
        )
        var added = 0
        slots.forEachIndexed { idx, slot ->
            if (slot.slotId !in existingIds) {
                val (role, instr) = defaultRoles[idx % defaultRoles.size]
                upsertRoomMember(context, TeamMember(roomId, slot.slotId, role, instr, true))
                added++
            }
        }
        return added
    }

    fun buildRecentContextBlock(context: Context, roomId: String, limit: Int = 5): String {
        val msgs = getMiuseTalkMessages(context, roomId)
            .filter { it.sender != "Sistem Miuse" && it.text.isNotBlank() }
            .takeLast(limit)
        if (msgs.isEmpty()) return ""
        return msgs.joinToString("\n") { m ->
            "- ${m.sender}: ${m.text.replace("\n", " ").take(260)}"
        }
    }

    fun buildTeamRosterSummary(context: Context, roomId: String): String {
        val slotsById = getSlots(context).associateBy { it.slotId }
        val members = getRoomMembers(context, roomId).filter { it.enabled && slotsById.containsKey(it.slotId) }
        if (members.isNotEmpty()) {
            return members.joinToString(", ") { m ->
                val name = slotsById[m.slotId]?.name ?: "Akun ${m.slotId}"
                "$name (${m.role})"
            }
        }
        return getSlots(context).filter { it.isWarm }.joinToString(", ") { it.name }
    }

    // ==================== UNLIMITED PEER-TO-PEER RELAY ENGINE ====================
    @Synchronized
    fun startRelaySession(context: Context, roomId: String, maxRounds: Int): String {
        val sid = UUID.randomUUID().toString()
        val o = JSONObject().apply {
            put("sessionId", sid)
            put("roomId", roomId)
            put("active", true)
            put("roundsUsed", 0)
            put("maxRounds", maxRounds) // 0 = Unlimited (∞)
            put("updatedAt", System.currentTimeMillis())
        }
        writeJsonObject(context, FILE_RELAY, o)
        return sid
    }

    @Synchronized
    fun stopRelaySession(context: Context) {
        val o = readJsonObject(context, FILE_RELAY)
        o.put("active", false)
        writeJsonObject(context, FILE_RELAY, o)
    }

    @Synchronized
    fun isRelayActive(context: Context, roomId: String): Boolean {
        val o = readJsonObject(context, FILE_RELAY)
        return o.optBoolean("active", false) && o.optString("roomId") == roomId
    }

    @Synchronized
    fun claimNextRelayTurn(context: Context, roomId: String, currentSlotId: Int, replyText: String): RelayTurnResult? {
        val settings = getSettings(context)
        if (!settings.teamRelayEnabled) return null

        val o = readJsonObject(context, FILE_RELAY)
        if (!o.optBoolean("active", false)) return null
        if (o.optString("roomId") != roomId) return null

        // Optional graceful stop tag if AI explicitly finishes a meeting
        if (replyText.contains("[STOP_DISKUSI]", ignoreCase = true) || replyText.contains("[SELESAI_RAPAT]", ignoreCase = true)) {
            o.put("active", false)
            writeJsonObject(context, FILE_RELAY, o)
            return null
        }

        val roundsUsed = o.optInt("roundsUsed", 0)
        val maxRounds = o.optInt("maxRounds", settings.teamRelayMaxRounds)
        // maxRounds == 0 means UNLIMITED (∞) — never stop by round counter!
        if (maxRounds > 0 && roundsUsed >= maxRounds) {
            o.put("active", false)
            writeJsonObject(context, FILE_RELAY, o)
            return null
        }

        val liveSlots = syncLiveWarmStates(context)
        val slotsById = liveSlots.associateBy { it.slotId }
        val configuredMembers = getRoomMembers(context, roomId).filter { it.enabled }

        // Build ordered pool of eligible members excluding current speaker (prefer warm, allow auto-wake if closed!)
        val allEligible: List<Pair<SlotAccount, TeamMember?>> = if (configuredMembers.isNotEmpty()) {
            configuredMembers.mapNotNull { m ->
                val sl = slotsById[m.slotId]
                if (sl != null && sl.slotId != currentSlotId) sl to m else null
            }
        } else {
            liveSlots
                .filter { it.slotId != currentSlotId }
                .sortedBy { it.slotId }
                .map { it to null }
        }
        val healthyEligible = if (settings.smartTokenRotationEnabled) {
            val nonLow = allEligible.filterNot { isSlotLowToken(it.first, settings) }
            if (nonLow.isNotEmpty()) nonLow else allEligible
        } else allEligible
        val warmEligible = healthyEligible.filter { it.first.isWarm }
        val candidatePairs = if (warmEligible.isNotEmpty()) warmEligible else healthyEligible

        if (candidatePairs.isEmpty()) {
            o.put("active", false)
            writeJsonObject(context, FILE_RELAY, o)
            return null
        }

        // Priority 1: Explicit @mention inside AI's reply
        val mentions = Regex("@([A-Za-z0-9_]+)").findAll(replyText).map { it.groupValues[1].lowercase() }.toSet()
        val mentionedPair = if (mentions.isNotEmpty()) {
            candidatePairs.firstOrNull { (slot, _) ->
                val clean = slot.name.replace(" ", "").lowercase()
                clean in mentions || slot.name.lowercase() in mentions
            }
        } else null

        // Priority 2: Ordered round-robin respecting Team Member panel order
        val nextPair = mentionedPair ?: run {
            if (configuredMembers.isNotEmpty()) {
                val allEnabledIds = configuredMembers.map { it.slotId }
                val curIdx = allEnabledIds.indexOf(currentSlotId)
                val orderedAfter = if (curIdx >= 0) {
                    allEnabledIds.drop(curIdx + 1) + allEnabledIds.take(curIdx)
                } else allEnabledIds
                val firstWarmId = orderedAfter.firstOrNull { id -> candidatePairs.any { it.first.slotId == id } }
                candidatePairs.firstOrNull { it.first.slotId == firstWarmId } ?: candidatePairs.first()
            } else {
                candidatePairs.firstOrNull { it.first.slotId > currentSlotId } ?: candidatePairs.first()
            }
        }

        val nextRound = roundsUsed + 1
        o.put("roundsUsed", nextRound)
        o.put("lastSpeakerSlotId", currentSlotId)
        o.put("updatedAt", System.currentTimeMillis())
        if (maxRounds > 0 && nextRound >= maxRounds) {
            o.put("active", false)
        }
        writeJsonObject(context, FILE_RELAY, o)

        val (nextSlot, nextMember) = nextPair
        val delayMs = (settings.teamRelayDelaySec.coerceIn(1, 15) * 1000L)
        return RelayTurnResult(
            nextSlotId = nextSlot.slotId,
            nextSlotName = nextSlot.name,
            nextRole = nextMember?.role?.ifBlank { "Anggota Tim" } ?: "Anggota Tim",
            nextInstruction = nextMember?.instruction.orEmpty(),
            roundNumber = nextRound,
            maxRounds = maxRounds,
            delayMs = delayMs,
            isNextWarm = nextSlot.isWarm
        )
    }


    // ==================== SMART TOKEN ROTATION ====================
    fun isSlotLowToken(slot: SlotAccount, settings: AppSettings): Boolean {
        return slot.weeklyTokenPercent in 0 until settings.tokenLowThresholdPercent.coerceIn(1, 50)
    }

    fun selectHealthySlots(context: Context, slots: List<SlotAccount>): List<SlotAccount> {
        val st = getSettings(context)
        if (!st.smartTokenRotationEnabled) return slots
        val healthy = slots.filterNot { isSlotLowToken(it, st) }
        return if (healthy.isNotEmpty()) healthy else slots
    }

    fun pickBestAvailableSlot(context: Context, preferredSlotId: Int = 0): SlotAccount? {
        val slots = syncLiveWarmStates(context)
        if (slots.isEmpty()) return null
        val st = getSettings(context)
        if (preferredSlotId > 0) {
            val preferred = slots.firstOrNull { it.slotId == preferredSlotId }
            if (preferred != null && (!st.smartTokenRotationEnabled || !isSlotLowToken(preferred, st))) {
                return preferred
            }
        }
        val pool = selectHealthySlots(context, slots)
        return pool.sortedWith(
            compareByDescending<SlotAccount> { it.isWarm }
                .thenByDescending { if (it.weeklyTokenPercent >= 0) it.weeklyTokenPercent else 50 }
        ).firstOrNull()
    }

    // ==================== LOCAL SCHEDULER (CRON OTOMATIS) ====================
    fun getScheduledTasks(context: Context): List<ScheduledTask> {
        val arr = readJsonObject(context, FILE_SCHEDULES).optJSONArray("tasks") ?: return emptyList()
        val out = mutableListOf<ScheduledTask>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ScheduledTask(
                    id = o.optString("id"),
                    title = o.optString("title", "Jadwal Otomatis"),
                    actionType = o.optString("actionType", "CHAT_PROMPT"),
                    targetSlotId = o.optInt("targetSlotId", 0),
                    payload = o.optString("payload", ""),
                    browserUrl = o.optString("browserUrl", "https://pr.social"),
                    scheduleType = o.optString("scheduleType", "DAILY_TIME"),
                    hour = o.optInt("hour", 7),
                    minute = o.optInt("minute", 0),
                    intervalMinutes = o.optInt("intervalMinutes", 60),
                    enabled = o.optBoolean("enabled", true),
                    lastRunTs = o.optLong("lastRunTs", 0L),
                    lastResult = o.optString("lastResult", "")
                )
            )
        }
        return out
    }

    fun saveScheduledTasks(context: Context, list: List<ScheduledTask>) {
        val arr = JSONArray()
        for (t in list) {
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("actionType", t.actionType)
                put("targetSlotId", t.targetSlotId)
                put("payload", t.payload)
                put("browserUrl", t.browserUrl)
                put("scheduleType", t.scheduleType)
                put("hour", t.hour)
                put("minute", t.minute)
                put("intervalMinutes", t.intervalMinutes)
                put("enabled", t.enabled)
                put("lastRunTs", t.lastRunTs)
                put("lastResult", t.lastResult)
            })
        }
        writeJsonObject(context, FILE_SCHEDULES, JSONObject().put("tasks", arr))
    }

    fun upsertScheduledTask(context: Context, task: ScheduledTask) {
        val list = getScheduledTasks(context).toMutableList()
        val idx = list.indexOfFirst { it.id == task.id }
        if (idx >= 0) list[idx] = task else list.add(0, task)
        saveScheduledTasks(context, list)
    }

    fun deleteScheduledTask(context: Context, id: String) {
        saveScheduledTasks(context, getScheduledTasks(context).filterNot { it.id == id })
    }

    // ==================== PUSTAKA PROMPT (PROMPT VAULT) ====================
    private fun ensurePromptsRoot(context: Context): JSONObject {
        val o = readJsonObject(context, FILE_PROMPTS)
        if (!o.has("items")) {
            val defaults = listOf(
                PromptTemplate(
                    id = "tpl_team_collab",
                    title = "Rapat Kerja Sama Tim",
                    category = "Tim",
                    body = "Kita mulai rapat tim. Bagi tugas jelas sesuai peran masing-masing, jawab singkat maksimal 5 poin, jangan mengulang poin sebelumnya, lalu oper ke @nama rekan berikutnya.",
                    isPinned = true
                ),
                PromptTemplate(
                    id = "tpl_browser_check",
                    title = "Cek Tugas Browser Agent",
                    category = "Browser",
                    body = "Cek daftar tugas terbaru di halaman ini, pilih tugas yang masih tersedia dan paling menguntungkan, lalu klik ambil tugasnya.",
                    isPinned = true
                ),
                PromptTemplate(
                    id = "tpl_content_hook",
                    title = "Ide Konten & Hook Viral",
                    category = "Konten",
                    body = "Buatkan 5 ide konten singkat lengkap dengan hook 3 detik pertama, poin isi utama, dan call-to-action yang natural.",
                    isPinned = false
                ),
                PromptTemplate(
                    id = "tpl_daily_report",
                    title = "Lapor Progres Harian",
                    category = "Tugas",
                    body = "Lapor progres singkat saat ini: 1) Apa yang sudah selesai, 2) Apa yang sedang jalan, 3) Hambatan jika ada, 4) Rencana langkah berikutnya.",
                    isPinned = false
                )
            )
            val arr = JSONArray()
            defaults.forEach { p ->
                arr.put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("category", p.category)
                    put("body", p.body)
                    put("isPinned", p.isPinned)
                    put("updatedAt", p.updatedAt)
                })
            }
            o.put("items", arr)
            writeJsonObject(context, FILE_PROMPTS, o)
        }
        return o
    }

    fun getPromptTemplates(context: Context): List<PromptTemplate> {
        val arr = ensurePromptsRoot(context).optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<PromptTemplate>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                PromptTemplate(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    category = o.optString("category", "Umum"),
                    body = o.optString("body"),
                    isPinned = o.optBoolean("isPinned", false),
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            )
        }
        return out.sortedWith(compareByDescending<PromptTemplate> { it.isPinned }.thenByDescending { it.updatedAt })
    }

    fun savePromptTemplates(context: Context, list: List<PromptTemplate>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("category", p.category)
                put("body", p.body)
                put("isPinned", p.isPinned)
                put("updatedAt", p.updatedAt)
            })
        }
        writeJsonObject(context, FILE_PROMPTS, JSONObject().put("items", arr))
    }

    fun upsertPromptTemplate(context: Context, item: PromptTemplate) {
        val list = getPromptTemplates(context).toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx >= 0) list[idx] = item else list.add(0, item)
        savePromptTemplates(context, list)
    }

    fun deletePromptTemplate(context: Context, id: String) {
        savePromptTemplates(context, getPromptTemplates(context).filterNot { it.id == id })
    }

    // ==================== CUSTOM BROWSER BOOKMARKS ====================
    private fun ensureBookmarksRoot(context: Context): JSONObject {
        val o = readJsonObject(context, FILE_BOOKMARKS)
        if (!o.has("items")) {
            val arr = JSONArray().apply {
                put(JSONObject().put("id", "bm_pr").put("title", "pr.social").put("url", "https://pr.social"))
                put(JSONObject().put("id", "bm_turbo").put("title", "turboabonnes").put("url", "https://app.turboabonnes.com"))
                put(JSONObject().put("id", "bm_google").put("title", "Google").put("url", "https://www.google.com"))
            }
            o.put("items", arr)
            writeJsonObject(context, FILE_BOOKMARKS, o)
        }
        return o
    }

    fun getBrowserBookmarks(context: Context): List<BrowserBookmark> {
        val arr = ensureBookmarksRoot(context).optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            BrowserBookmark(o.optString("id"), o.optString("title"), o.optString("url"))
        }
    }

    fun addBrowserBookmark(context: Context, title: String, url: String) {
        val root = ensureBookmarksRoot(context)
        val arr = root.optJSONArray("items") ?: JSONArray()
        arr.put(JSONObject().put("id", "bm_${System.currentTimeMillis()}").put("title", title).put("url", url))
        root.put("items", arr)
        writeJsonObject(context, FILE_BOOKMARKS, root)
    }

    fun deleteBrowserBookmark(context: Context, id: String) {
        val root = ensureBookmarksRoot(context)
        val arr = root.optJSONArray("items") ?: return
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != id) kept.put(o)
        }
        root.put("items", kept)
        writeJsonObject(context, FILE_BOOKMARKS, root)
    }

    // ==================== LOCAL FULL BACKUP & RESTORE ====================
    @Synchronized
    fun exportFullBackupJson(context: Context): String {
        val bundle = JSONObject().apply {
            put("app", "Miuse")
            put("version", "5.0.0")
            put("exportedAt", System.currentTimeMillis())
            put("settings", readJsonObject(context, FILE_SETTINGS))
            put("slots", readJsonObject(context, FILE_SLOTS))
            put("stats", readJsonObject(context, FILE_STATS))
            put("miuseTalk", ensureMiuseTalkRoot(context))
            put("schedules", readJsonObject(context, FILE_SCHEDULES))
            put("prompts", ensurePromptsRoot(context))
            put("bookmarks", ensureBookmarksRoot(context))
            put("notes", readJsonObject(context, FILE_NOTES))
        }
        return bundle.toString(2)
    }

    @Synchronized
    fun importFullBackupJson(context: Context, rawJson: String): Boolean {
        return try {
            val bundle = JSONObject(rawJson)
            if (bundle.optString("app") != "Miuse") return false
            bundle.optJSONObject("settings")?.let { writeJsonObject(context, FILE_SETTINGS, it) }
            bundle.optJSONObject("slots")?.let { writeJsonObject(context, FILE_SLOTS, it) }
            bundle.optJSONObject("stats")?.let { writeJsonObject(context, FILE_STATS, it) }
            bundle.optJSONObject("miuseTalk")?.let { writeJsonObject(context, FILE_MIUSETALK, it) }
            bundle.optJSONObject("schedules")?.let { writeJsonObject(context, FILE_SCHEDULES, it) }
            bundle.optJSONObject("prompts")?.let { writeJsonObject(context, FILE_PROMPTS, it) }
            bundle.optJSONObject("bookmarks")?.let { writeJsonObject(context, FILE_BOOKMARKS, it) }
            bundle.optJSONObject("notes")?.let { writeJsonObject(context, FILE_NOTES, it) }
            true
        } catch (_: Throwable) {
            false
        }
    }

}
