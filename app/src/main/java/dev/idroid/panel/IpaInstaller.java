// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.content.Context;
import android.net.Uri;
import android.system.Os;
import android.system.OsConstants;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class IpaInstaller {

    public static String queue(Context c, File home, Uri uri, String name) throws IOException {
        File inbox = new File(home, "root/private/var/mobile/Media/iDroidInbox");
        File jbInbox = new File(home, "root/private/var/jb/var/mobile/Media/iDroidInbox");
        File targetInbox = inbox.exists() ? inbox : jbInbox;
        if (!targetInbox.isDirectory() && !targetInbox.mkdirs()) {
            targetInbox = inbox;
            targetInbox.mkdirs();
        }

        String jobId = "job_" + System.currentTimeMillis() + "_" + Math.abs(new Random().nextInt());
        File part = new File(targetInbox, jobId + ".part");
        File finalDest = new File(targetInbox, jobId);

        try {
            if (!part.mkdir()) throw new IOException("Nie można utworzyć katalogu roboczego dla IPA");
            String base = part.getCanonicalPath() + File.separator;
            int files = 0;
            try (InputStream in = c.getContentResolver().openInputStream(uri);
                 ZipInputStream zip = new ZipInputStream(new BufferedInputStream(in))) {
                byte[] buf = new byte[1 << 16];
                for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                    String entryName = e.getName();
                    if (!entryName.startsWith("Payload/")) continue;
                    File out = new File(part, entryName);
                    if (!out.getCanonicalPath().startsWith(base)) throw new IOException("Błędna ścieżka w archiwum IPA");
                    if (e.isDirectory()) { out.mkdirs(); continue; }
                    out.getParentFile().mkdirs();
                    try (OutputStream os = new FileOutputStream(out)) {
                        for (int n; (n = zip.read(buf)) > 0; ) os.write(buf, 0, n);
                    }
                    out.setExecutable(true, false);
                    files++;
                }
            }
            if (files == 0) throw new IOException("To nie jest prawidłowe IPA (brak folderu Payload/)");
            if (!part.renameTo(finalDest)) throw new IOException("Nie można opublikować pakietu IPA w skrzynce gościa");
        } catch (IOException | RuntimeException e) {
            deleteTree(part);
            throw e;
        }
        wake(new File(targetInbox, ".wake"));
        return jobId;
    }

    private static boolean deleteTree(File f) {
        if (f.isDirectory()) {
            File[] cs = f.listFiles();
            if (cs != null) for (File c : cs) deleteTree(c);
        }
        return f.delete();
    }

    private static void wake(File fifo) {
        try {
            FileDescriptor fd = Os.open(fifo.getPath(), OsConstants.O_WRONLY | OsConstants.O_NONBLOCK, 0);
            try { Os.write(fd, new byte[] {'\n'}, 0, 1); } finally { Os.close(fd); }
        } catch (Exception ignored) { }
    }
}
