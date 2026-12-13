package com.miparking.app

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ParkingReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> MonitorService.start(c)

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val d: BluetoothDevice? = if (Build.VERSION.SDK_INT >= 33)
                    i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                else @Suppress("DEPRECATION") i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                val name = try { d?.name } catch (_: SecurityException) { null } ?: return
                if (!name.trim().equals(Store.deviceName(c).trim(), ignoreCase = true)) return
                val pending = goAsync()
                Parking.saveHere(c, name, false) { pending.finish() }
            }
        }
    }
}
