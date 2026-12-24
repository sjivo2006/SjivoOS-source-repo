// SPDX-License-Identifier: GPL-3.0-or-later
package dev.asoft.runtime;

import android.content.Context;
import android.net.Uri;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Isolated package extractor & launcher for ASoft iOS Runtime (alpersamur3/asoft-ios-android).
 * Stores extracted IPA bundles inside files/asoft/apps/ and manages execution
 * independently from tiann/iDroid.
 */
public final class AsoftIpaRunner {

    public static String installIpaToAsoft(Context context, Uri uri, String appName) throws IOException {
        File appsDir = AsoftCoreBridge.getAsoftAppsDir(context);
        String safeId = "asoft_app_" + System.currentTimeMillis();
        File targetAppDir = new File(appsDir, safeId);

        if (!targetAppDir.mkdirs()) {
            throw new IOException("Nie można utworzyć katalogu aplikacji ASoft: " + targetAppDir.getAbsolutePath());
        }

        int fileCount = 0;
        byte[] buf = new byte[64 * 1024];

        try (InputStream in = context.getContentResolver().openInputStream(uri);
             ZipInputStream zip = new ZipInputStream(new BufferedInputStream(in))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                String entryName = entry.getName();
                if (!entryName.startsWith("Payload/")) continue;

                File outFile = new File(targetAppDir, entryName);
                if (!outFile.getCanonicalPath().startsWith(targetAppDir.getCanonicalPath() + File.separator)) {
                    throw new IOException("Ścieżka poza katalogiem docelowym ASoft");
                }

                if (entry.isDirectory()) {
                    outFile.mkdirs();
                    continue;
                }

                outFile.getParentFile().mkdirs();
                try (OutputStream os = new FileOutputStream(outFile)) {
                    for (int n; (n = zip.read(buf)) > 0; ) {
                        os.write(buf, 0, n);
                    }
                }
                outFile.setExecutable(true, false);
                fileCount++;
            }
        }

        if (fileCount == 0) {
            deleteTree(targetAppDir);
            throw new IOException("Brak prawidłowej struktury Payload/ w pliku IPA");
        }

        File meta = new File(targetAppDir, "asoft_manifest.json");
        try (FileOutputStream fos = new FileOutputStream(meta)) {
            String json = "{\n" +
                "  \"id\": \"" + safeId + "\",\n" +
                "  \"name\": \"" + appName.replace("\"", "\\\"") + "\",\n" +
                "  \"engine\": \"ASoft iOS Subsystem\",\n" +
                "  \"timestamp\": " + System.currentTimeMillis() + "\n" +
                "}\n";
            fos.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        return safeId;
    }

    private static boolean deleteTree(File file) {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    deleteTree(child);
                }
            }
        }
        return file.delete();
    }
}
