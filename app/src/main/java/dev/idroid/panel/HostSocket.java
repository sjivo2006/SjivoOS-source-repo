// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class HostSocket implements Closeable {
    private final LocalSocket socket;

    private HostSocket(LocalSocket socket) {
        this.socket = socket;
    }

    public static HostSocket connect(File path) throws IOException {
        LocalSocket s = new LocalSocket(LocalSocket.SOCKET_STREAM);
        s.connect(new LocalSocketAddress(path.getPath(), LocalSocketAddress.Namespace.FILESYSTEM));
        return new HostSocket(s);
    }

    public InputStream getInputStream() throws IOException {
        return socket.getInputStream();
    }

    public OutputStream getOutputStream() throws IOException {
        return socket.getOutputStream();
    }

    public void setSoTimeout(int ms) {}

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
