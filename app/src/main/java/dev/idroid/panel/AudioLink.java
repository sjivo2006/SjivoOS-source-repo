// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class AudioLink {
    private static final String TAG = "SjivoAudio";
    private static final int FORMAT = 0x55414449; // 'IDAU'

    private volatile boolean running = true;
    private boolean started;
    private File path;
    private Thread thread;

    public AudioLink() {}

    public synchronized void start(Context context, File path) {
        if (!running || started || path == null) return;
        this.path = path;
        this.started = true;
        this.running = true;
        thread = new Thread(this::run, "sjivo-audio-worker");
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
    }

    private void run() {
        byte[] header = new byte[16];
        byte[] rawBuf = new byte[8192];
        ByteBuffer directBuf = ByteBuffer.allocateDirect(8192).order(ByteOrder.LITTLE_ENDIAN);

        while (running) {
            if (path == null || !path.exists()) {
                try { Thread.sleep(200); } catch (InterruptedException e) { break; }
                continue;
            }
            try (HostSocket s = HostSocket.connect(path)) {
                DataInputStream in = new DataInputStream(s.getInputStream());
                in.readFully(header);
                ByteBuffer h = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
                int magic = h.getInt();
                int rate = h.getInt();
                int channels = h.getInt();
                int bits = h.getInt();

                if (magic != FORMAT || (bits != 16 && bits != 32) || channels < 1 || channels > 2 || rate < 8000 || rate > 192000) {
                    throw new IOException("Invalid audio header: " + Integer.toHexString(magic) + " bits=" + bits);
                }

                int encoding = bits == 32 ? AudioFormat.ENCODING_PCM_FLOAT : AudioFormat.ENCODING_PCM_16BIT;
                int mask = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
                int minBytes = AudioTrack.getMinBufferSize(rate, mask, encoding);
                if (minBytes <= 0) minBytes = 16384;

                AudioTrack track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder()
                                .setSampleRate(rate).setChannelMask(mask)
                                .setEncoding(encoding).build())
                        .setBufferSizeInBytes(minBytes * 2)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build();

                track.play();
                Log.i(TAG, "AudioTrack playing PCM (" + rate + " Hz, " + channels + "ch, " + bits + "-bit)");

                while (running) {
                    int len = in.read(rawBuf, 0, rawBuf.length);
                    if (len <= 0) break;
                    directBuf.clear();
                    directBuf.put(rawBuf, 0, len);
                    directBuf.flip();
                    track.write(directBuf, len, AudioTrack.WRITE_BLOCKING);
                }

                track.stop();
                track.release();
            } catch (Exception e) {
                if (!running) break;
                try { Thread.sleep(300); } catch (InterruptedException ignored) { break; }
            }
        }
    }
}
