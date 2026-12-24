// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object IosLocationBridge {
    private const val MAGIC = 0x4C4F4345

    @SuppressLint("MissingPermission")
    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockFile = File(home, "location.sock")
        runCatching {
            val lm = app.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
            val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: Location(LocationManager.GPS_PROVIDER).apply {
                    latitude = 52.2297
                    longitude = 21.0122
                    altitude = 112.0
                }

            val buf = ByteBuffer.allocate(32).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(MAGIC)
                putDouble(loc.latitude)
                putDouble(loc.longitude)
                putFloat(loc.altitude.toFloat())
                putFloat(loc.accuracy)
            }
            FileOutputStream(sockFile, true).use { it.write(buf.array()) }
        }.onFailure {
            Log.w("IosLocationBridge", "Location bridge error: ${it.message}")
        }
    }
}
