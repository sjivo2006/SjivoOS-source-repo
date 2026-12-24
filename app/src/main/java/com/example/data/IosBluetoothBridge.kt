// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object IosBluetoothBridge {
    private const val MAGIC = 0x544F4F42

    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockFile = File(home, "bluetooth.sock")
        runCatching {
            val bm = app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = bm?.adapter ?: BluetoothAdapter.getDefaultAdapter() ?: return
            val enabled = adapter.isEnabled

            val buf = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(MAGIC)
                putInt(if (enabled) 1 else 0)
                putLong(0L)
            }
            FileOutputStream(sockFile, true).use { it.write(buf.array()) }
        }.onFailure {
            Log.w("IosBluetoothBridge", "Bluetooth bridge error: ${it.message}")
        }
    }
}
