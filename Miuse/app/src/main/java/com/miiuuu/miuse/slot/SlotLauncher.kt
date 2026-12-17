package com.miiuuu.miuse.slot

import android.content.Context
import android.content.Intent
import com.miiuuu.miuse.service.*

object SlotLauncher {
    const val ACTION_BROADCAST_SEND = "com.miiuuu.miuse.ACTION_BROADCAST_SEND"
    const val ACTION_MIUSETALK_PROMPT = "com.miiuuu.miuse.ACTION_MIUSETALK_PROMPT"
    const val ACTION_MIUSETALK_PULL_LAST = "com.miiuuu.miuse.ACTION_MIUSETALK_PULL_LAST"
    const val ACTION_MIUSETALK_UPDATED = "com.miiuuu.miuse.ACTION_MIUSETALK_UPDATED"
    const val ACTION_MIUSETALK_STATUS = "com.miiuuu.miuse.ACTION_MIUSETALK_STATUS"
    const val ACTION_SLOT_UPDATED = "com.miiuuu.miuse.ACTION_SLOT_UPDATED"
    const val ACTION_RELOAD_PROXY = "com.miiuuu.miuse.ACTION_RELOAD_PROXY"
    const val ACTION_SYNC_USAGE = "com.miiuuu.miuse.ACTION_SYNC_USAGE"
    const val ACTION_OPEN_BROWSER = "com.miiuuu.miuse.ACTION_OPEN_BROWSER"
    const val ACTION_WARMUP_PING = "com.miiuuu.miuse.ACTION_WARMUP_PING"
    const val ACTION_CLEAR_CACHE = "com.miiuuu.miuse.ACTION_CLEAR_CACHE"
    const val ACTION_APPLY_UA = "com.miiuuu.miuse.ACTION_APPLY_UA"
    const val ACTION_RUN_AGENT_GOAL = "com.miiuuu.miuse.ACTION_RUN_AGENT_GOAL"
    const val ACTION_KILL_SLOT = "com.miiuuu.miuse.ACTION_KILL_SLOT"

    const val EXTRA_SLOT_ID = "extra_slot_id"
    const val EXTRA_BROADCAST_MESSAGE = "extra_broadcast_message"
    const val EXTRA_TALK_MESSAGE = "extra_talk_message"
    const val EXTRA_TALK_ROOM_ID = "extra_talk_room_id"
    const val EXTRA_TALK_REQ_ID = "extra_talk_req_id"
    const val EXTRA_TALK_STATUS_TEXT = "extra_talk_status_text"
    const val EXTRA_WAKE_ONLY = "extra_wake_only"
    const val EXTRA_BROWSER_URL = "extra_browser_url"
    const val EXTRA_OPEN_BROWSER_FIRST = "extra_open_browser_first"
    const val EXTRA_SYNC_USAGE_NOW = "extra_sync_usage_now"
    const val EXTRA_AUTO_RETURN = "extra_auto_return"
    const val EXTRA_AGENT_GOAL = "extra_agent_goal"
    const val EXTRA_SILENT_QUOTA_CHECK = "extra_silent_quota_check"

    fun activityClassFor(slotId: Int): Class<out BaseAccountActivity> = when (slotId) {
        1 -> Acc1Activity::class.java
        2 -> Acc2Activity::class.java
        3 -> Acc3Activity::class.java
        4 -> Acc4Activity::class.java
        5 -> Acc5Activity::class.java
        6 -> Acc6Activity::class.java
        7 -> Acc7Activity::class.java
        8 -> Acc8Activity::class.java
        9 -> Acc9Activity::class.java
        10 -> Acc10Activity::class.java
        11 -> Acc11Activity::class.java
        12 -> Acc12Activity::class.java
        else -> AccPoolActivity::class.java
    }

    fun keepAliveServiceFor(slotId: Int): Class<out BaseSlotKeepAliveService> = when (slotId) {
        1 -> SlotKeepAliveService1::class.java
        2 -> SlotKeepAliveService2::class.java
        3 -> SlotKeepAliveService3::class.java
        4 -> SlotKeepAliveService4::class.java
        5 -> SlotKeepAliveService5::class.java
        6 -> SlotKeepAliveService6::class.java
        7 -> SlotKeepAliveService7::class.java
        8 -> SlotKeepAliveService8::class.java
        9 -> SlotKeepAliveService9::class.java
        10 -> SlotKeepAliveService10::class.java
        11 -> SlotKeepAliveService11::class.java
        12 -> SlotKeepAliveService12::class.java
        else -> SlotKeepAliveServicePool::class.java
    }

    fun openSlot(
        context: Context,
        slotId: Int,
        broadcastMessage: String? = null,
        wakeOnly: Boolean = false,
        talkMessage: String? = null,
        talkRoomId: String? = null,
        talkReqId: String? = null,
        openBrowserUrl: String? = null,
        syncUsageNow: Boolean = false,
        autoReturnToTalk: Boolean = false,
        agentGoal: String? = null
    ) {
        val intent = Intent(context, activityClassFor(slotId)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NEW_DOCUMENT)
            putExtra(EXTRA_SLOT_ID, slotId)
            if (!broadcastMessage.isNullOrBlank()) putExtra(EXTRA_BROADCAST_MESSAGE, broadcastMessage)
            if (!talkMessage.isNullOrBlank()) {
                putExtra(EXTRA_TALK_MESSAGE, talkMessage)
                putExtra(EXTRA_TALK_ROOM_ID, talkRoomId ?: "general")
                putExtra(EXTRA_TALK_REQ_ID, talkReqId ?: "")
            }
            if (!openBrowserUrl.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_BROWSER_FIRST, true)
                putExtra(EXTRA_BROWSER_URL, openBrowserUrl)
            }
            putExtra(EXTRA_SYNC_USAGE_NOW, syncUsageNow)
            putExtra(EXTRA_WAKE_ONLY, wakeOnly)
            putExtra(EXTRA_AUTO_RETURN, autoReturnToTalk)
            if (!agentGoal.isNullOrBlank()) putExtra(EXTRA_AGENT_GOAL, agentGoal)
        }
        context.startActivity(intent)
    }

    fun triggerUsageSync(context: Context, slotId: Int) {
        val intent = Intent(ACTION_SYNC_USAGE).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId) // 0 = all warm slots
        }
        context.sendBroadcast(intent)
    }

    fun sendTalkPromptToWarmSlot(context: Context, slotId: Int, roomId: String, reqId: String, message: String) {
        val intent = Intent(ACTION_MIUSETALK_PROMPT).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId)
            putExtra(EXTRA_TALK_ROOM_ID, roomId)
            putExtra(EXTRA_TALK_REQ_ID, reqId)
            putExtra(EXTRA_TALK_MESSAGE, message)
        }
        context.sendBroadcast(intent)
    }

    fun pullLastReplyFromWarmSlot(context: Context, slotId: Int, roomId: String) {
        val intent = Intent(ACTION_MIUSETALK_PULL_LAST).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId)
            putExtra(EXTRA_TALK_ROOM_ID, roomId)
        }
        context.sendBroadcast(intent)
    }

    fun reloadProxyForSlot(context: Context, slotId: Int) {
        val intent = Intent(ACTION_RELOAD_PROXY).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId) // 0 = all slots
        }
        context.sendBroadcast(intent)
    }

    fun notifyTalkStatus(context: Context, roomId: String, statusText: String) {
        val intent = Intent(ACTION_MIUSETALK_STATUS).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_TALK_ROOM_ID, roomId)
            putExtra(EXTRA_TALK_STATUS_TEXT, statusText)
        }
        context.sendBroadcast(intent)
    }

    fun notifyTalkUpdated(context: Context, roomId: String) {
        val intent = Intent(ACTION_MIUSETALK_UPDATED).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_TALK_ROOM_ID, roomId)
        }
        context.sendBroadcast(intent)
    }

    fun killSlotRam(context: Context, slotId: Int) {
        val intent = Intent(ACTION_KILL_SLOT).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId)
        }
        context.sendBroadcast(intent)
        try {
            context.stopService(Intent(context, keepAliveServiceFor(slotId)))
        } catch (_: Throwable) {}
    }

    fun sendWarmupPing(context: Context, slotId: Int) {
        val intent = Intent(ACTION_WARMUP_PING).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId) // 0 = all warm slots
        }
        context.sendBroadcast(intent)
    }

    fun clearSlotCache(context: Context, slotId: Int) {
        val intent = Intent(ACTION_CLEAR_CACHE).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId)
        }
        context.sendBroadcast(intent)
    }

    fun reloadSlotUserAgent(context: Context, slotId: Int) {
        val intent = Intent(ACTION_APPLY_UA).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId)
        }
        context.sendBroadcast(intent)
    }

    fun runAgentGoalOnSlot(context: Context, slotId: Int, url: String, goal: String) {
        val slot = com.miiuuu.miuse.data.AppStore.getSlot(context, slotId)
        if (slot?.isWarm == true) {
            val intent = Intent(ACTION_RUN_AGENT_GOAL).apply {
                setPackage(context.packageName)
                putExtra(EXTRA_SLOT_ID, slotId)
                putExtra(EXTRA_BROWSER_URL, url)
                putExtra(EXTRA_AGENT_GOAL, goal)
            }
            context.sendBroadcast(intent)
        } else {
            openSlot(context, slotId, openBrowserUrl = url.ifBlank { "https://pr.social" }, agentGoal = goal)
        }
    }


    fun notifySlotUpdated(context: Context, slotId: Int) {
        val intent = Intent(ACTION_SLOT_UPDATED).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_SLOT_ID, slotId)
        }
        context.sendBroadcast(intent)
    }

}
