// SPDX-License-Identifier: GPL-3.0-or-later
package com.example.data

import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.os.Process
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight Kotlin client for ikernel's panel.sock Unix stream protocol
 * (mirrors dev.idroid.panel.PanelLink):
 * - Receives IDPW (power / refresh rate / brightness) and fallback IDFB (RGBA8888 frames)
 * - Sends IDNP (suppress CPU frame copies when GPU DisplayLink is active)
 * - Sends IDTM + IDTC multi-touch events and IDKY Home/Power buttons
 */
class IosPanelClient(
    private val socketFile: File,
    private val useGpuDisplayLink: Boolean,
    private val onConnectionChanged: (Boolean) -> Unit,
    private val onPowerChanged: (on: Boolean, hz: Int) -> Unit,
    private val onSoftwareFrame: (width: Int, height: Int, rgba: ByteArray) -> Unit
) {
    private val running = AtomicBoolean(false)
    private val sendQueue = LinkedBlockingQueue<ByteArray>(512)
    @Volatile
    private var activeSocket: LocalSocket? = null
    private var readerThread: Thread? = null
    private var writerThread: Thread? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return
        readerThread = Thread(::readLoop, "sjivo-panel-in").apply { isDaemon = true; start() }
        writerThread = Thread(::writeLoop, "sjivo-panel-out").apply { isDaemon = true; start() }
    }

    fun stop() {
        if (!running.compareAndSet(true, false)) return
        sendQueue.clear()
        val s = activeSocket
        activeSocket = null
        runCatching { s?.shutdownInput() }
        runCatching { s?.shutdownOutput() }
        runCatching { s?.close() }
        readerThread?.interrupt()
        writerThread?.interrupt()
    }

    fun sendTouch(nanos: Long, finger: Int, phase: Int, x: Float, y: Float) {
        if (!running.get()) return
        val buf = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(MAGIC_TIME).putLong(nanos).putLong(0L)
        buf.putInt(MAGIC_TOUCH).putInt(finger).putInt(phase).putFloat(x).putFloat(y)
        offer(buf.array())
    }

    fun sendStylusPencil(nanos: Long, phase: Int, x: Float, y: Float, pressure: Float, tilt: Float) {
        if (!running.get()) return
        val buf = ByteBuffer.allocate(48).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(MAGIC_TIME).putLong(nanos).putLong(0L)
        buf.putInt(MAGIC_TOUCH).putInt(0).putInt(phase).putFloat(x).putFloat(y)
        buf.putFloat(pressure).putFloat(tilt)
        offer(buf.array())
    }

    fun tapConsumerKey(usage: Int) {
        if (!running.get()) return
        val buf = ByteBuffer.allocate(40).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(MAGIC_KEY).putInt(PAGE_CONSUMER).putInt(usage).putInt(1).putInt(0)
        buf.putInt(MAGIC_KEY).putInt(PAGE_CONSUMER).putInt(usage).putInt(0).putInt(0)
        offer(buf.array())
    }

    fun pressConsumerKey(usage: Int, down: Boolean) {
        if (!running.get()) return
        val buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(MAGIC_KEY).putInt(PAGE_CONSUMER).putInt(usage).putInt(if (down) 1 else 0).putInt(0)
        offer(buf.array())
    }

    private fun offer(bytes: ByteArray) {
        if (!sendQueue.offer(bytes)) {
            sendQueue.poll()
            sendQueue.offer(bytes)
        }
    }

    private fun readLoop() {
        val header = ByteArray(16)
        var attempt = 0
        while (running.get()) {
            var notified = false
            var localSocket: LocalSocket? = null
            try {
                val sock = LocalSocket(LocalSocket.SOCKET_STREAM)
                localSocket = sock
                sock.connect(LocalSocketAddress(socketFile.absolutePath, LocalSocketAddress.Namespace.FILESYSTEM))
                if (sock.peerCredentials.uid != Process.myUid()) {
                    throw IOException("Unauthorized panel socket uid")
                }
                activeSocket = sock
                attempt = 0

                onConnectionChanged(true)
                notified = true

                val input = DataInputStream(sock.inputStream)
                var frameBytes: ByteArray? = null
                var cursorBytes: ByteArray? = null

                while (running.get()) {
                    input.readFully(header)
                    val h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                    val magic = h.int
                    val a = h.int
                    val b = h.int
                    @Suppress("UNUSED_VARIABLE")
                    val c = h.int

                    when (magic) {
                        MAGIC_POWER -> onPowerChanged(a != 0, b)
                        MAGIC_FRAME -> {
                            if (a > 0 && b > 0 && a <= 4096 && b <= 4096) {
                                val size = a * b * 4
                                val buf = if (frameBytes?.size == size) frameBytes!! else ByteArray(size).also { frameBytes = it }
                                input.readFully(buf, 0, size)
                                if (running.get()) onSoftwareFrame(a, b, buf)
                            } else {
                                throw IOException("Invalid frame dims: ${a}x${b}")
                            }
                        }
                        MAGIC_CURSOR_IMAGE -> {
                            if (a > 0 && b > 0 && a <= 1024 && b <= 1024) {
                                val size = a * b * 4
                                val buf = if (cursorBytes?.size == size) cursorBytes!! else ByteArray(size).also { cursorBytes = it }
                                input.readFully(buf, 0, size)
                            }
                        }
                        MAGIC_COLOR_MATRIX -> {
                            val body = ByteArray(36)
                            input.readFully(body)
                        }
                        MAGIC_SENSOR_RATE,
                        MAGIC_CURSOR_POS,
                        MAGIC_KEYBOARD_LEDS,
                        MAGIC_GAMEPAD_LIGHTS,
                        MAGIC_GAMEPAD_COLOR,
                        MAGIC_GAMEPAD_ENABLE,
                        MAGIC_GAMEPAD_MOTOR -> Unit
                        else -> Unit
                    }
                }
            } catch (_: IOException) {
                // Kernel not listening yet or exited; retry while running
            } finally {
                if (activeSocket === localSocket) activeSocket = null
                runCatching { localSocket?.close() }
                if (notified) onConnectionChanged(false)
            }
            if (!running.get()) break
            try {
                val delayMs = (120L + (attempt++ * 80L)).coerceAtMost(600L)
                Thread.sleep(delayMs)
            } catch (_: InterruptedException) {
                break
            }
        }
    }

    private fun writeLoop() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_DISPLAY) }
        while (running.get()) {
            val packet = try {
                sendQueue.take()
            } catch (_: InterruptedException) {
                break
            }
            val out: OutputStream? = runCatching { activeSocket?.outputStream }.getOrNull()
            if (out != null) {
                runCatching {
                    out.write(packet)
                    out.flush()
                }
            }
        }
    }

    companion object {
        private const val MAGIC_FRAME = 0x42464449       // 'IDFB'
        private const val MAGIC_POWER = 0x57504449       // 'IDPW'
        private const val MAGIC_TOUCH = 0x43544449       // 'IDTC'
        private const val MAGIC_KEY = 0x594B4449         // 'IDKY'
        private const val MAGIC_TIME = 0x4D544449        // 'IDTM'
        private const val MAGIC_NO_PICTURES = 0x504E4449 // 'IDNP'
        private const val MAGIC_SENSOR_RATE = 0x52534449 // 'IDSR'
        private const val MAGIC_CURSOR_IMAGE = 0x42434449 // 'IDCB'
        private const val MAGIC_CURSOR_POS = 0x50434449   // 'IDCP'
        private const val MAGIC_COLOR_MATRIX = 0x58434449 // 'IDCX'
        private const val MAGIC_KEYBOARD_LEDS = 0x4C4B4449
        private const val MAGIC_GAMEPAD_LIGHTS = 0x4C474449
        private const val MAGIC_GAMEPAD_COLOR = 0x43474449
        private const val MAGIC_GAMEPAD_ENABLE = 0x45474449
        private const val MAGIC_GAMEPAD_MOTOR = 0x56474449

        const val PAGE_CONSUMER = 0x0C
        const val USAGE_POWER = 0x30
        const val USAGE_HOME = 0x40

        const val TOUCH_DOWN = 0
        const val TOUCH_MOVE = 1
        const val TOUCH_UP = 2
        const val TOUCH_CANCEL = 3
    }
}
