package com.filelite.debug;

import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import java.io.*;
import java.util.Enumeration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Operasi file yang tidak pernah gagal diam-diam. Jalankan di luar thread utama. */
public final class SafeFiles {

    public static void copy(File src, File dst, boolean overwrite, AtomicBoolean cancel)
            throws IOException {
        check(src, dst, overwrite);
        File tmp = sibling(dst, "tmp");
        try {
            copyTree(src, tmp, cancel);
            commit(tmp, dst);
        } finally {
            if (tmp.exists()) cleanup(tmp);
        }
    }

    public static void move(File src, File dst, boolean overwrite, AtomicBoolean cancel)
            throws IOException {
        check(src, dst, overwrite);
        stop(cancel);
        if (!dst.exists() && src.renameTo(dst)) return;
        copy(src, dst, overwrite, cancel);
        try {
            delete(src, new AtomicBoolean());
        } catch (IOException e) {
            // Salinan tujuan sengaja dipertahankan agar tidak ada data hilang.
            throw new IOException("Sudah disalin ke " + dst + ", tapi sumber belum terhapus penuh: "
                    + e.getMessage(), e);
        }
    }

    /** Hapus permanen TIDAK bisa di-rollback. Berhenti di kegagalan pertama. */
    public static void delete(File f, AtomicBoolean cancel) throws IOException {
        stop(cancel);
        if (!isLink(f) && f.isDirectory()) {
            File[] children = f.listFiles();
            if (children == null) throw new IOException("Tidak bisa membaca folder: " + f);
            for (File c : children) delete(c, cancel);
        }
        if (!f.delete()) throw new IOException("Gagal menghapus: " + f);
    }

    /** dstDir harus belum ada. Gagal atau batal berarti tidak ada hasil setengah jadi. */
    public static void unzip(File zip, File dstDir, AtomicBoolean cancel) throws IOException {
        if (dstDir.exists()) throw new IOException("Folder tujuan sudah ada: " + dstDir);
        File tmp = sibling(dstDir, "tmp");
        try (ZipFile z = new ZipFile(zip)) {
            if (!tmp.mkdirs()) throw new IOException("Gagal membuat folder sementara");
            String root = tmp.getCanonicalPath() + File.separator;
            Enumeration<? extends ZipEntry> entries = z.entries();
            while (entries.hasMoreElements()) {
                stop(cancel);
                ZipEntry e = entries.nextElement();
                File out = new File(tmp, e.getName());
                if (!(out.getCanonicalPath() + File.separator).startsWith(root)) {
                    throw new IOException("Entri ZIP berbahaya: " + e.getName());
                }
                if (e.isDirectory()) {
                    mkdirs(out);
                } else {
                    mkdirs(out.getParentFile());
                    if (out.exists()) throw new IOException("Entri ZIP ganda: " + e.getName());
                    try (InputStream in = z.getInputStream(e)) {
                        write(in, out, cancel);
                    }
                }
            }
            commit(tmp, dstDir);
        } finally {
            if (tmp.exists()) cleanup(tmp);
        }
    }

    private static void check(File src, File dst, boolean overwrite) throws IOException {
        if (!src.exists()) throw new FileNotFoundException("Sumber tidak ditemukan: " + src);
        String s = src.getCanonicalPath(), d = dst.getCanonicalPath();
        if (s.equals(d)) throw new IOException("Sumber dan tujuan sama");
        if (d.startsWith(s + File.separator)) throw new IOException("Tujuan ada di dalam sumber");
        if (dst.isDirectory()) throw new IOException("Folder tujuan sudah ada, tidak ditimpa: " + dst);
        if (dst.exists() && (!overwrite || src.isDirectory())) {
            throw new IOException("Tujuan sudah ada: " + dst);
        }
    }

    private static void copyTree(File src, File dst, AtomicBoolean cancel) throws IOException {
        stop(cancel);
        if (isLink(src)) throw new IOException("Symlink tidak disalin: " + src);
        if (src.isDirectory()) {
            mkdirs(dst);
            File[] children = src.listFiles();
            if (children == null) throw new IOException("Tidak bisa membaca folder: " + src);
            for (File c : children) copyTree(c, new File(dst, c.getName()), cancel);
        } else {
            try (InputStream in = new FileInputStream(src)) {
                write(in, dst, cancel);
            }
        }
    }

    private static void write(InputStream in, File out, AtomicBoolean cancel) throws IOException {
        try (FileOutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) != -1) {
                stop(cancel);
                os.write(buf, 0, n);
            }
            os.getFD().sync();
        }
    }

    /** Pindahkan hasil sementara ke tujuan; file lama dikembalikan bila gagal. */
    private static void commit(File tmp, File dst) throws IOException {
        File backup = null;
        if (dst.exists()) {
            backup = sibling(dst, "bak");
            if (!dst.renameTo(backup)) throw new IOException("Gagal mengamankan file lama: " + dst);
        }
        if (!tmp.renameTo(dst)) {
            if (backup != null && !backup.renameTo(dst)) {
                throw new IOException("Gagal menimpa. File lama ada di: " + backup);
            }
            throw new IOException("Gagal menyelesaikan: " + dst);
        }
        if (backup != null && !backup.delete()) AppLog.w("SafeFiles", "Cadangan tersisa: " + backup);
    }

    private static File sibling(File f, String kind) {
        return new File(f.getAbsoluteFile().getParentFile(),
                "." + kind + "-" + System.nanoTime());
    }

    private static void cleanup(File tmp) {
        try {
            delete(tmp, new AtomicBoolean());
        } catch (IOException e) {
            AppLog.w("SafeFiles", "File sementara tersisa: " + tmp, e);
        }
    }

    private static boolean isLink(File f) throws IOException {
        try {
            return OsConstants.S_ISLNK(Os.lstat(f.getAbsolutePath()).st_mode);
        } catch (ErrnoException e) {
            throw new IOException("Tidak bisa memeriksa: " + f, e);
        }
    }

    private static void mkdirs(File d) throws IOException {
        if (!d.isDirectory() && !d.mkdirs()) throw new IOException("Gagal membuat folder: " + d);
    }

    private static void stop(AtomicBoolean cancel) throws InterruptedIOException {
        if (cancel.get()) throw new InterruptedIOException("Dibatalkan");
    }
}
