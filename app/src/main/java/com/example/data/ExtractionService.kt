package com.example.data

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

/** Utrzymuje proces i procesor aktywne podczas wypakowywania IPSW. */
class ExtractionService : Service() {
    private var lock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("ipsw", "IPSW", NotificationManager.IMPORTANCE_LOW))
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "ipsw")
            else @Suppress("DEPRECATION") Notification.Builder(this)
        val note = builder.setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Instalacja IPSW trwa").setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(7, note)
        if (lock == null) {
            lock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sjivoos:ipsw").apply { acquire(6 * 3600_000L) }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        lock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            val i = Intent(context, ExtractionService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
        }
        fun stop(context: Context) { context.stopService(Intent(context, ExtractionService::class.java)) }
    }
}
