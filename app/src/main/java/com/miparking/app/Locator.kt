package com.miparking.app

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper

object Locator {
    /** Llama a cb (en el hilo principal) con la mejor ubicación disponible, o null. */
    @SuppressLint("MissingPermission")
    fun get(c: Context, timeoutMs: Long, cb: (Location?) -> Unit) {
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val now = System.currentTimeMillis()

        val last: Location? = try {
            lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }
                .maxByOrNull { it.time }
        } catch (_: Exception) { null }

        // Si hay un fix muy reciente y preciso, usarlo directamente.
        if (last != null && now - last.time < 60_000 && last.accuracy <= 50f) {
            cb(last); return
        }

        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { try { lm.isProviderEnabled(it) } catch (_: Exception) { false } }
        if (providers.isEmpty()) { cb(last); return }

        var done = false
        val handler = Handler(Looper.getMainLooper())
        val cancel = CancellationSignal()
        fun finish(l: Location?) {
            if (done) return
            done = true
            cancel.cancel()
            cb(l ?: last)
        }
        handler.postDelayed({ finish(null) }, timeoutMs)

        try {
            if (Build.VERSION.SDK_INT >= 30) {
                providers.forEach { p ->
                    lm.getCurrentLocation(p, cancel, c.mainExecutor) { l -> if (l != null) finish(l) }
                }
            } else {
                @Suppress("DEPRECATION")
                providers.forEach { p ->
                    lm.requestSingleUpdate(p, { l -> finish(l) }, Looper.getMainLooper())
                }
            }
        } catch (_: Exception) { finish(null) }
    }
}
