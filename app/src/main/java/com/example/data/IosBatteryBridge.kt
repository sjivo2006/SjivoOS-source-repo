// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Port of tiann/iDroid BatteryLink.java.
 * Publishes live Android battery status into battery.sock for iOS powerd.
 */
object IosBatteryBridge {
    private const val MAGIC = 0x54424449 // 'IDBT'
    private var receiver: BroadcastReceiver? = null

    fun start(context: Context, home: File) {
        val app = context.applicationContext
        if (receiver != null) return
        val sockFile = File(home, "battery.sock")

        receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                publish(app, sockFile, intent)
            }
        }.also {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            if (Build.VERSION.SDK_INT >= 33) {
                app.registerReceiver(it, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                app.registerReceiver(it, filter)
            }
        }

        val initial = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (initial != null) {
            publish(app, sockFile, initial)
        }
    }

    fun stop(context: Context) {
        receiver?.let {
            runCatching { context.applicationContext.unregisterReceiver(it) }
            receiver = null
        }
    }

    private fun publish(context: Context, sockFile: File, intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0 || scale <= 0) return
        val percent = maxOf(0, minOf(100, level * 100 / scale))
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val microamps = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        val current = if (microamps == Int.MIN_VALUE) 0 else kotlin.math.abs(microamps / 1000)
        val adjustedCurrent = if (status != BatteryManager.BATTERY_STATUS_CHARGING) -current else current
        val microampHours = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: -1
        val charge = if (microampHours == Int.MIN_VALUE || microampHours <= 0) -1 else microampHours / 1000
        val cycles = if (Build.VERSION.SDK_INT >= 34) intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) else -1

        val buf = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(MAGIC)
            putInt(percent)
            putInt(status)
            putInt(plugged)
            putInt(if (intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) 1 else 0)
            putInt(intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0))
            putInt(intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0))
            putInt(adjustedCurrent)
            putInt(charge)
            putInt(cycles)
        }

        runCatching {
            if (sockFile.exists() && sockFile.canWrite()) {
                FileOutputStream(sockFile, true).use { it.write(buf.array()) }
            }
        }.onFailure {
            Log.w("IosBatteryBridge", "Cannot write battery state: ${it.message}")
        }
    }
}
