package com.miparking.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Parking {
    private const val CH = "parking"

    fun saveHere(c: Context, device: String, force: Boolean, done: (Boolean) -> Unit) {
        val last = Store.load(c).firstOrNull()
        // Evita duplicados si el sistema envía la desconexión varias veces.
        if (!force && last != null && System.currentTimeMillis() - last.time < 30_000) {
            done(false); return
        }
        val ok = c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!ok) {
            notify(c, "Parking: falta el permiso de ubicación", "Ábrela y concede el permiso.", null)
            done(false); return
        }
        Locator.get(c, 20_000) { loc ->
            if (loc != null) {
                val s = Store.Spot(System.currentTimeMillis(), loc.latitude, loc.longitude, loc.accuracy, device)
                Store.add(c, s)
                val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(s.time))
                notify(c, "Coche aparcado a las $hora", "Toca para abrir en el mapa (±${s.acc.toInt()} m)", s.url())
                done(true)
            } else {
                notify(c, "Parking: no se pudo obtener la ubicación", "Activa el GPS y la ubicación.", null)
                done(false)
            }
        }
    }

    private fun notify(c: Context, title: String, text: String, url: String?) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "Aparcamientos", NotificationManager.IMPORTANCE_DEFAULT))
        val intent = if (url != null) Intent(Intent.ACTION_VIEW, Uri.parse(url))
        else Intent(c, MainActivity::class.java)
        val pi = PendingIntent.getActivity(c, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(c, CH)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(pi).setAutoCancel(true).build()
        try { nm.notify(2, n) } catch (_: Exception) {}
    }
}
