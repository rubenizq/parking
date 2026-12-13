package com.miparking.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object Store {
    data class Spot(val time: Long, val lat: Double, val lon: Double, val acc: Float, val device: String) {
        fun url() = "https://www.google.com/maps/search/?api=1&query=$lat,$lon"
    }

    private fun p(c: Context) = c.getSharedPreferences("parking", Context.MODE_PRIVATE)

    fun deviceName(c: Context): String = p(c).getString("device", "My Radio") ?: "My Radio"
    fun setDeviceName(c: Context, n: String) = p(c).edit().putString("device", n.trim()).apply()

    @Synchronized
    fun load(c: Context): List<Spot> {
        val out = ArrayList<Spot>()
        try {
            val a = JSONArray(p(c).getString("spots", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(Spot(o.getLong("t"), o.getDouble("lat"), o.getDouble("lon"),
                    o.optDouble("acc", 0.0).toFloat(), o.optString("dev", "")))
            }
        } catch (_: Exception) {}
        return out
    }

    @Synchronized
    private fun save(c: Context, list: List<Spot>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("t", it.time).put("lat", it.lat).put("lon", it.lon)
                .put("acc", it.acc.toDouble()).put("dev", it.device))
        }
        p(c).edit().putString("spots", a.toString()).apply()
    }

    @Synchronized
    fun add(c: Context, s: Spot) = save(c, (listOf(s) + load(c)).take(500))

    @Synchronized
    fun remove(c: Context, s: Spot) = save(c, load(c).filter { it.time != s.time })

    @Synchronized
    fun clear(c: Context) = save(c, emptyList())
}
