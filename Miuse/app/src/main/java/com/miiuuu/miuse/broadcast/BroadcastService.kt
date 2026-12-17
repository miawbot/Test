package com.miiuuu.miuse.broadcast

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.miiuuu.miuse.R
import com.miiuuu.miuse.data.AppStore
import com.miiuuu.miuse.slot.SlotLauncher
import kotlinx.coroutines.*

class BroadcastService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val message = intent?.getStringExtra("message").orEmpty()
        val slotIds = intent?.getIntArrayExtra("slot_ids") ?: intArrayOf()
        val wakeOnly = intent?.getBooleanExtra("wake_only", false) ?: false

        val chId = "miuse_broadcast"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(chId, "Broadcast Progres", NotificationManager.IMPORTANCE_LOW))
        }
        val n = NotificationCompat.Builder(this, chId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(if (wakeOnly) "Membangunkan semua akun..." else "Sedang Broadcast Miuse")
            .setContentText("Memproses ${slotIds.size} akun satu per satu")
            .setOngoing(true)
            .build()
        startForeground(3001, n)

        scope.launch {
            for (slotId in slotIds) {
                val slot = AppStore.getSlot(this@BroadcastService, slotId)
                if (wakeOnly) {
                    AppStore.setBroadcastStatus(this@BroadcastService, slotId, "SENDING", "Membangunkan...")
                    withContext(Dispatchers.Main) {
                        SlotLauncher.openSlot(this@BroadcastService, slotId, null, true)
                    }
                    delay(1800L)
                    AppStore.setBroadcastStatus(this@BroadcastService, slotId, "SENT", "Tab hangat")
                } else {
                    AppStore.setBroadcastStatus(this@BroadcastService, slotId, "SENDING", "Mengirim pesan...")
                    if (slot?.isWarm == true) {
                        val bIntent = Intent(SlotLauncher.ACTION_BROADCAST_SEND).apply {
                            setPackage(packageName)
                            putExtra(SlotLauncher.EXTRA_SLOT_ID, slotId)
                            putExtra(SlotLauncher.EXTRA_BROADCAST_MESSAGE, message)
                        }
                        sendBroadcast(bIntent)
                    } else {
                        withContext(Dispatchers.Main) {
                            SlotLauncher.openSlot(this@BroadcastService, slotId, message, false)
                        }
                    }
                    delay(3200L)
                }
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
