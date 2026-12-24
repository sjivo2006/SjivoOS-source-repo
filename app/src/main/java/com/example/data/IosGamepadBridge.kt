// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.util.Log
import android.view.InputDevice
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object IosGamepadBridge {
    private const val MAGIC = 0x50474449

    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockFile = File(home, "gamepad.sock")
        runCatching {
            val deviceIds = InputDevice.getDeviceIds()
            for (id in deviceIds) {
                val dev = InputDevice.getDevice(id) ?: continue
                val sources = dev.sources
                if ((sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) {
                    val name = dev.name
                    val buf = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN).apply {
                        putInt(MAGIC)
                        putInt(0)
                        putFloat(0f)
                        putFloat(0f)
                        putFloat(0f)
                        putFloat(0f)
                        putFloat(0f)
                        putFloat(0f)
                        putInt(0)
                    }
                    FileOutputStream(sockFile, true).use { it.write(buf.array()) }
                    BridgeLogger.log(app, "gamepad", "Detected gamepad: $name")
                }
            }
        }.onFailure {
            Log.w("IosGamepadBridge", "Gamepad bridge error: ${it.message}")
        }
    }
}
