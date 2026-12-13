package com.miparking.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Menu
import android.view.ViewGroup
import android.widget.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var list: ListView
    private lateinit var status: TextView
    private var spots = listOf<Store.Spot>()
    private val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        title = "Parking"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        status = TextView(this).apply { textSize = 15f }
        root.addView(status)
        root.addView(row(btn("📍 Guardar aquí") { saveNow() }, btn("🔋 Ayuda Pixel") { showHelp() }))
        root.addView(row(btn("🔵 Dispositivo") { askDevice() }, btn("🔐 Permisos") { askPermissions() }))
        list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        list.setOnItemClickListener { _, _, pos, _ -> openMap(spots[pos]) }
        list.setOnItemLongClickListener { _, _, pos, _ -> itemMenu(spots[pos]); true }
        askPermissions()
    }

    override fun onResume() {
        super.onResume()
        refresh()
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) MonitorService.start(this)
    }

    private fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false; setOnClickListener { f() }
    }

    private fun row(vararg v: Button) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        v.forEach { addView(it, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)) }
    }

    private fun missing(): List<String> {
        val m = mutableListOf<String>()
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) m.add("ubicación")
        if (Build.VERSION.SDK_INT >= 29 && !granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) m.add("ubicación \"todo el tiempo\"")
        if (Build.VERSION.SDK_INT >= 31 && !granted(Manifest.permission.BLUETOOTH_CONNECT)) m.add("Bluetooth")
        if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) m.add("notificaciones")
        return m
    }

    private fun refresh() {
        spots = Store.load(this)
        val miss = missing()
        status.text = "Vigilando: ${Store.deviceName(this)}\n" +
                (if (miss.isEmpty()) "Permisos: todo correcto ✅" else "⚠️ Faltan permisos: ${miss.joinToString()}") +
                "\nToca un aparcamiento para abrirlo en el mapa. Mantén pulsado para compartir o borrar."
        val items = spots.map { "${fmt.format(Date(it.time))}\n${"%.5f".format(Locale.US, it.lat)}, ${"%.5f".format(Locale.US, it.lon)}  (±${it.acc.toInt()} m)" }
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, items)
    }

    private fun askPermissions() {
        val need = mutableListOf<String>()
        fun add(p: String) { if (!granted(p)) need.add(p) }
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.isNotEmpty()) requestPermissions(need.toTypedArray(), 1) else askBackground()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        refresh()
        if (code == 1) askBackground()
    }

    private fun askBackground() {
        if (Build.VERSION.SDK_INT < 29 || !granted(Manifest.permission.ACCESS_FINE_LOCATION)) return
        if (granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) return
        AlertDialog.Builder(this)
            .setTitle("Ubicación todo el tiempo")
            .setMessage("Para guardar el aparcamiento con la app cerrada, elige \"Permitir todo el tiempo\" en la ubicación de la app.")
            .setPositiveButton("Continuar") { _, _ ->
                if (Build.VERSION.SDK_INT >= 30) openAppSettings()
                else requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 2)
            }
            .setNegativeButton("Ahora no", null).show()
    }

    private fun saveNow() {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) { askPermissions(); return }
        Toast.makeText(this, "Obteniendo ubicación…", Toast.LENGTH_SHORT).show()
        Parking.saveHere(this, "Manual", true) { refresh() }
    }

    private fun askDevice() {
        val et = EditText(this).apply { setText(Store.deviceName(this@MainActivity)); setSingleLine() }
        AlertDialog.Builder(this)
            .setTitle("Nombre del dispositivo Bluetooth")
            .setMessage("Tal como aparece en los ajustes de Bluetooth.")
            .setView(et)
            .setPositiveButton("Guardar") { _, _ ->
                if (et.text.isNotBlank()) Store.setDeviceName(this, et.text.toString()); refresh()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun openMap(s: Store.Spot) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url()))) }
        catch (_: Exception) { Toast.makeText(this, "No hay app para abrir el enlace", Toast.LENGTH_SHORT).show() }
    }

    private fun itemMenu(s: Store.Spot) {
        AlertDialog.Builder(this)
            .setItems(arrayOf("Abrir en el mapa", "Compartir enlace", "Borrar")) { _, w ->
                when (w) {
                    0 -> openMap(s)
                    1 -> startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Mi coche está aquí: ${s.url()}")
                    }, "Compartir"))
                    2 -> { Store.remove(this, s); refresh() }
                }
            }.show()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add("Borrar historial"); return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        AlertDialog.Builder(this).setMessage("¿Borrar todo el historial?")
            .setPositiveButton("Borrar") { _, _ -> Store.clear(this); refresh() }
            .setNegativeButton("Cancelar", null).show()
        return true
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun showHelp() {
        AlertDialog.Builder(this)
            .setTitle("Configuración para Google Pixel")
            .setMessage(
                "Pulsa \"Ajustes de la app\" y revisa esto:\n\n" +
                "1. Uso de batería de la app → \"Sin restricciones\" (también puedes pulsar \"Sin restricciones\" aquí abajo).\n\n" +
                "2. Desactiva \"Poner en pausa la actividad de la app si no se usa\" (o \"Quitar permisos y liberar espacio\"). En Pixel es lo que más rompe esta app: si pasan semanas sin abrirla, Android le revoca los permisos.\n\n" +
                "3. Permisos → Ubicación → \"Permitir todo el tiempo\" y activa \"Usar ubicación precisa\".\n\n" +
                "4. Permisos → Dispositivos cercanos (Bluetooth) → Permitir. Notificaciones → Permitir.\n\n" +
                "5. Ajustes → Batería → Ahorro de batería: mejor desactivado o con esta app como excepción. La batería adaptable puede dejarse activada si la app está en \"Sin restricciones\".\n\n" +
                "6. No cierres la app con \"Forzar detención\": mientras esté detenida no recibe nada hasta que la abras de nuevo. Deslizarla de recientes es seguro.\n\n" +
                "El inicio automático al reiniciar ya funciona sin ajustes en Pixel. La notificación \"Parking activo\" es necesaria para mantenerla viva."
            )
            .setPositiveButton("Sin restricciones") { _, _ ->
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                } catch (_: Exception) { openAppSettings() }
            }
            .setNeutralButton("Ajustes de la app") { _, _ -> openAppSettings() }
            .setNegativeButton("Cerrar", null)
            .show()
    }
}
