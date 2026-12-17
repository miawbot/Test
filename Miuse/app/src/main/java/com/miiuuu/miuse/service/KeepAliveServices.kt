package com.miiuuu.miuse.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.miiuuu.miuse.R
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.data.MiuseTalkMessage
import com.miiuuu.miuse.data.ScheduledTask
import com.miiuuu.miuse.slot.SlotLauncher
import java.util.Calendar
import java.util.UUID

class KeepAliveService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastWarmupRunMs = 0L

    private val automationTicker = object : Runnable {
        override fun run() {
            try {
                tickAutoWarmup()
                tickScheduledTasks()
            } catch (_: Throwable) {}
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val chId = "miuse_keepalive"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(chId, "Slot Tetap Hidup", NotificationManager.IMPORTANCE_LOW))
        }
        val n = NotificationCompat.Builder(this, chId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Miuse v5.1.0 Aktif")
            .setContentText("Menjaga slot hangat, Jadwal Otomatis, Auto-Warmup & Auto-Approve")
            .setOngoing(true)
            .build()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0
        try {
            ServiceCompat.startForeground(this, 1001, n, fgsType)
        } catch (_: Throwable) {
            startForeground(1001, n)
        }

        handler.removeCallbacks(automationTicker)
        handler.postDelayed(automationTicker, 15_000L)
        return START_STICKY
    }

    private fun tickAutoWarmup() {
        val st = AppStore.getSettings(this)
        if (!st.autoWarmupEnabled) return
        val intervalMs = st.autoWarmupIntervalMin.coerceIn(3, 120) * 60_000L
        val now = System.currentTimeMillis()
        if (now - lastWarmupRunMs < intervalMs) return
        lastWarmupRunMs = now
        SlotLauncher.sendWarmupPing(this, 0)
    }

    private fun tickScheduledTasks() {
        val tasks = AppStore.getScheduledTasks(this)
        if (tasks.isEmpty()) return
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        val curHour = cal.get(Calendar.HOUR_OF_DAY)
        val curMin = cal.get(Calendar.MINUTE)
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        for (task in tasks) {
            if (!task.enabled) continue
            val shouldRun = when (task.scheduleType) {
                "INTERVAL_MIN" -> {
                    val gapMs = task.intervalMinutes.coerceIn(5, 1440) * 60_000L
                    (now - task.lastRunTs) >= gapMs
                }
                else -> { // DAILY_TIME
                    val dueToday = (curHour > task.hour) || (curHour == task.hour && curMin >= task.minute)
                    val notRanToday = task.lastRunTs < todayStart
                    val withinWindow = (curHour == task.hour && (curMin - task.minute) in 0..4)
                    dueToday && notRanToday && withinWindow
                }
            }
            if (shouldRun) {
                executeScheduledTask(task)
            }
        }
    }

    private fun executeScheduledTask(task: ScheduledTask) {
        val bestSlot = AppStore.pickBestAvailableSlot(this, task.targetSlotId)
        val resultMsg: String
        if (bestSlot == null) {
            resultMsg = "Gagal: belum ada akun terdaftar"
        } else {
            when (task.actionType) {
                "BROWSER_AGENT" -> {
                    SlotLauncher.runAgentGoalOnSlot(
                        this,
                        bestSlot.slotId,
                        task.browserUrl.ifBlank { "https://pr.social" },
                        task.payload.ifBlank { "Cek halaman ini dan lakukan langkah terbaik." }
                    )
                    resultMsg = "Agent dijalankan di ${bestSlot.name}"
                }
                "TEAM_TALK" -> {
                    val roomId = "general"
                    val prompt = task.payload.ifBlank { "Lapor progres jadwal otomatis." }
                    AppStore.addMiuseTalkMessage(
                        this,
                        MiuseTalkMessage(UUID.randomUUID().toString(), roomId, "Jadwal Otomatis", prompt)
                    )
                    val reqId = "sched_${System.currentTimeMillis()}"
                    if (bestSlot.isWarm) {
                        SlotLauncher.sendTalkPromptToWarmSlot(this, bestSlot.slotId, roomId, reqId, prompt)
                    } else {
                        SlotLauncher.openSlot(this, bestSlot.slotId, talkMessage = prompt, talkRoomId = roomId, talkReqId = reqId)
                    }
                    SlotLauncher.notifyTalkUpdated(this, roomId)
                    resultMsg = "Dikirim ke Tim via ${bestSlot.name}"
                }
                else -> { // CHAT_PROMPT
                    val prompt = task.payload.ifBlank { "Halo, cek status tugas terbaru." }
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
                    resultMsg = "Prompt dikirim ke ${bestSlot.name}"
                }
            }
        }
        AppStore.upsertScheduledTask(this, task.copy(lastRunTs = System.currentTimeMillis(), lastResult = resultMsg))
    }

    override fun onDestroy() {
        handler.removeCallbacks(automationTicker)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

abstract class BaseSlotKeepAliveService : Service() {
    abstract val slotId: Int
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val chId = "miuse_keepalive"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(chId, "Slot Tetap Hidup", NotificationManager.IMPORTANCE_LOW))
        }
        val n = NotificationCompat.Builder(this, chId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Akun $slotId tetap hangat")
            .setContentText("WebView aktif penuh di latar belakang")
            .setOngoing(true)
            .build()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else 0
        try {
            ServiceCompat.startForeground(this, 2000 + slotId, n, fgsType)
        } catch (_: Throwable) {
            startForeground(2000 + slotId, n)
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}

class SlotKeepAliveService1 : BaseSlotKeepAliveService() { override val slotId = 1 }
class SlotKeepAliveService2 : BaseSlotKeepAliveService() { override val slotId = 2 }
class SlotKeepAliveService3 : BaseSlotKeepAliveService() { override val slotId = 3 }
class SlotKeepAliveService4 : BaseSlotKeepAliveService() { override val slotId = 4 }
class SlotKeepAliveService5 : BaseSlotKeepAliveService() { override val slotId = 5 }
class SlotKeepAliveService6 : BaseSlotKeepAliveService() { override val slotId = 6 }
class SlotKeepAliveService7 : BaseSlotKeepAliveService() { override val slotId = 7 }
class SlotKeepAliveService8 : BaseSlotKeepAliveService() { override val slotId = 8 }
class SlotKeepAliveService9 : BaseSlotKeepAliveService() { override val slotId = 9 }
class SlotKeepAliveService10 : BaseSlotKeepAliveService() { override val slotId = 10 }
class SlotKeepAliveService11 : BaseSlotKeepAliveService() { override val slotId = 11 }
class SlotKeepAliveService12 : BaseSlotKeepAliveService() { override val slotId = 12 }
class SlotKeepAliveServicePool : BaseSlotKeepAliveService() { override val slotId = 99 }
