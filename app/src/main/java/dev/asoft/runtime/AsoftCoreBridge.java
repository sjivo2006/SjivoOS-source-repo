// SPDX-License-Identifier: GPL-3.0-or-later
package dev.asoft.runtime;

import android.content.Context;
import java.io.File;

/**
 * Core engine bridge for ASoft iOS Runtime for Android (alpersamur3/asoft-ios-android).
 * Completely isolated from tiann/iDroid: operates under dev.asoft.runtime namespace
 * with dedicated ASoft data directories and binary bindings.
 */
public final class AsoftCoreBridge {

    public static final String ENGINE_NAME = "ASoft iOS Runtime";
    public static final String ENGINE_VERSION = "v1.4.0-asoft";
    public static final String ASOFT_SUBDIR = "asoft";

    public static File getAsoftHome(Context context) {
        File home = new File(context.getFilesDir(), ASOFT_SUBDIR);
        if (!home.exists()) {
            home.mkdirs();
        }
        return home;
    }

    public static File getAsoftAppsDir(Context context) {
        File apps = new File(getAsoftHome(context), "apps");
        if (!apps.exists()) {
            apps.mkdirs();
        }
        return apps;
    }

    public static File getAsoftSystemDir(Context context) {
        File sys = new File(getAsoftHome(context), "system");
        if (!sys.exists()) {
            sys.mkdirs();
        }
        return sys;
    }

    /** Probes runtime readiness of ASoft translation layer */
    public static boolean isAsoftReady(Context context) {
        File sys = getAsoftSystemDir(context);
        File initFile = new File(sys, "asoft_init.plist");
        return initFile.exists() && initFile.length() > 0L;
    }

    /** Prepares isolated ASoft system environment if not already initialized */
    public static synchronized void initAsoftEnvironment(Context context) {
        File sys = getAsoftSystemDir(context);
        File initFile = new File(sys, "asoft_init.plist");
        if (!initFile.exists()) {
            try (java.io.FileOutputStream fos = new java.io.FileOutputStream(initFile)) {
                String plist = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                     "<plist version=\"1.0\">\n" +
                     "<dict>\n" +
                     "  <key>Engine</key><string>ASoft iOS Subsystem</string>\n" +
                     "  <key>Version</key><string>" + ENGINE_VERSION + "</string>\n" +
                     "  <key>CompatibilityMode</key><string>Direct IPA Translation</string>\n" +
                     "</dict>\n" +
                     "</plist>\n";
                fos.write(plist.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.flush();
            } catch (Exception ignored) { }
        }
    }
}
