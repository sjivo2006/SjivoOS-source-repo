// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.telephony.TelephonyManager
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

object IosCellularBridge {
    private const val MAGIC = 0x4C4C4543

    @SuppressLint("MissingPermission")
    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockFile = File(home, "cellular.sock")
        runCatching {
            val tm = app.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return
            val carrier = tm.networkOperatorName.ifBlank { "SjivoCarrier" }
            val mccMnc = tm.networkOperator ?: "26001"
            val mcc = mccMnc.take(3)
            val mnc = mccMnc.drop(3)
            val simState = tm.simState == TelephonyManager.SIM_STATE_READY

            val buf = ByteBuffer.allocate(128).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(MAGIC)
                putInt(if (simState) 1 else 0)
                putInt(mcc.toIntOrNull() ?: 260)
                putInt(mnc.toIntOrNull() ?: 1)
                val carrierBytes = carrier.toByteArray(StandardCharsets.UTF_8)
                put(carrierBytes.take(32).toByteArray())
                put(ByteArray(32 - minOf(32, carrierBytes.size)))
            }
            FileOutputStream(sockFile, true).use { it.write(buf.array()) }
        }.onFailure {
            Log.w("IosCellularBridge", "Cellular bridge error: ${it.message}")
        }
    }
}
