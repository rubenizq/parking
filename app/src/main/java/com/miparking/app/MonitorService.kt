package com.miparking.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/** Servicio mínimo en primer plano para que Android no mate la app. */
class MonitorService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("monitor", "Vigilancia", NotificationManager.IMPORTANCE_MIN))
        val n = Notification.Builder(this, "monitor")
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("Parking activo")
            .setContentText("Esperando desconexión de ${Store.deviceName(this)}")
            .setOngoing(true).build()
        try {
            if (Build.VERSION.SDK_INT >= 29)
                startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(1, n)
        } catch (e: Exception) { stopSelf() }
        return START_STICKY
    }

    companion object {
        fun start(c: Context) {
            try { c.startForegroundService(Intent(c, MonitorService::class.java)) } catch (_: Exception) {}
        }
    }
}
