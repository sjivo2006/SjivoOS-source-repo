// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.content.Context;
import java.io.File;

public final class PanelLink {
    public interface Listener {
        void onConnection(PanelLink source, int connection);
    }
    public PanelLink(Listener listener, Context context) {}
    public void start(File path) {}
    public void stop() {}
    public void touch(long nanos, int finger, int phase, float x, float y, boolean trackpad) {}
    public static File socketPath(Context c) {
        return new File(c.getFilesDir(), "sjivoos/panel.sock");
    }
}
