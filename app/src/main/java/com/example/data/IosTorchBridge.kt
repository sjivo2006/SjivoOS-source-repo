// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.hardware.camera2.CameraManager
import android.util.Log
import java.io.File
import java.io.RandomAccessFile

object IosTorchBridge {
    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockFile = File(home, "torch.sock")
        sockFile.delete()
        Thread({
            runCatching {
                val cm = app.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return@Thread
                val cameraId = cm.cameraIdList.firstOrNull() ?: return@Thread
                while (true) {
                    if (sockFile.exists()) {
                        val on = runCatching {
                            RandomAccessFile(sockFile, "r").use { it.readByte() != 0.toByte() }
                        }.getOrDefault(false)
                        runCatching { cm.setTorchMode(cameraId, on) }
                    }
                    Thread.sleep(200L)
                }
            }.onFailure {
                Log.w("IosTorchBridge", "Torch bridge error: ${it.message}")
            }
        }, "sjivo-torch-bridge").start()
    }
}
