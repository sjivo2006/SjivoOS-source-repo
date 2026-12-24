// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.io.File
import java.io.FileOutputStream

object IosMicrophoneBridge {
    private var isRecording = false
    private var recordThread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start(context: Context, home: File) {
        val sockFile = File(home, "mic.sock")
        if (isRecording) return
        isRecording = true

        recordThread = Thread({
            runCatching {
                val sampleRate = 48000
                val channelConfig = AudioFormat.CHANNEL_IN_MONO
                val audioFormat = AudioFormat.ENCODING_PCM_16BIT
                val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
                if (minBuf <= 0) return@Thread

                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    maxOf(minBuf, 8192)
                )

                if (recorder.state != AudioRecord.STATE_INITIALIZED) return@Thread
                recorder.startRecording()
                Log.i("IosMicrophoneBridge", "Started host microphone recording for iOS guest")

                val buffer = ByteArray(4096)
                while (isRecording) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0 && sockFile.exists()) {
                        runCatching {
                            FileOutputStream(sockFile, true).use { it.write(buffer, 0, read) }
                        }
                    }
                }

                recorder.stop()
                recorder.release()
            }.onFailure {
                Log.w("IosMicrophoneBridge", "Microphone recording error: ${it.message}")
            }
        }, "sjivo-mic-bridge").also { it.start() }
    }

    fun stop() {
        isRecording = false
        recordThread?.interrupt()
        recordThread = null
    }
}
