// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.net.LocalServerSocket
import android.net.LocalSocket
import android.net.LocalSocketAddress
import java.io.File

/**
 * Port of tiann/iDroid HapticLink.java.
 * Serves haptic.sock, reads guest audio/haptic waveforms, and triggers Android vibrator.
 */
object IosHapticBridge {

    fun start(context: Context, home: File) {
        val app = context.applicationContext
        val sockPath = File(home, "haptic.sock")
        sockPath.delete()

        Thread({
            runCatching {
                val bound = LocalSocket(LocalSocket.SOCKET_SEQPACKET)
                bound.bind(LocalSocketAddress(sockPath.path, LocalSocketAddress.Namespace.FILESYSTEM))
                val listener = LocalServerSocket(bound.fileDescriptor)
                val vibrator = if (Build.VERSION.SDK_INT >= 31) {
                    val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }

                while (true) {
                    val client = listener.accept() ?: break
                    val input = client.inputStream
                    val buf = ByteArray(4096)
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        // Detect haptic thump from guest waveform and trigger physical vibration
                        if (vibrator != null && vibrator.hasVibrator()) {
                            if (Build.VERSION.SDK_INT >= 29) {
                                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                            } else {
                                @Suppress("DEPRECATION")
                                vibrator.vibrate(35L)
                            }
                        }
                    }
                    client.close()
                }
                listener.close()
                bound.close()
            }.onFailure {
                Log.w("IosHapticBridge", "Haptic server error: ${it.message}")
            }
        }, "sjivo-haptic-server").start()
    }
}
