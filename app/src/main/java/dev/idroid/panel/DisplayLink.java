// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.os.Build;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.SurfaceView;

public final class DisplayLink {
    private static volatile PanelView owner;
    public static final boolean LOADED = load();

    private static boolean load() {
        try {
            System.loadLibrary("idroidpanel");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static synchronized void surface(PanelView view, Surface surface) {
        surface(view, view, surface);
    }

    public static synchronized void surface(PanelView view, SurfaceView target, Surface surface) {
        if (!LOADED || (surface == null && owner != view)) return;
        owner = surface == null ? null : view;
        SurfaceControl parent = surface != null && target != null && Build.VERSION.SDK_INT >= 34
                ? target.getSurfaceControl() : null;
        boolean validParent = parent != null && parent.isValid();
        setSurface(surface, validParent ? parent : null);
    }

    public static synchronized void panel(PanelView view, int left, int top, int width, int height,
                                          int quarterTurns, boolean on) {
        if (view == owner) setPanel(left, top, width, height, quarterTurns, on);
    }

    public static synchronized void alpha(PanelView view, float alpha) {
        if (view == owner) setAlpha(alpha);
    }

    public static synchronized void frameRate(PanelView view, float hz) {
        if (view == owner) setFrameRate(hz);
    }

    public static synchronized boolean onScreen(PanelView view) {
        return LOADED && view == owner && onScreenNative();
    }

    public static long frames() {
        return LOADED ? frameCount() : 0L;
    }

    private static native void setSurface(Surface surface, SurfaceControl parent);
    private static native void setPanel(int left, int top, int width, int height, int quarterTurns, boolean on);
    private static native void setAlpha(float alpha);
    private static native void setFrameRate(float hz);
    private static native boolean onScreenNative();
    private static native long frameCount();

    private DisplayLink() {}
}
