package com.vgi.core.database;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * FR-034 portable backup files. A copy saved outside the app is one ".vgi" file: a ZIP holding the
 * database ("vgi.db") and the growth photos ("photos/…"). It can be locked with a password: then the
 * ZIP is encrypted with AES-256-GCM under a key derived from the password with PBKDF2 (a random salt
 * per file). GCM also detects a wrong password or a changed file. Plain Java, so it is unit tested.
 */
public final class BackupArchive {

    public enum Kind { SQLITE, ARCHIVE, ENCRYPTED, UNKNOWN }

    static final byte[] MAGIC = "VGIENC01".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SQLITE = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);
    static final int ITERATIONS = 120_000;
    public static final int MIN_PASSWORD = 8;
    static final String DB_ENTRY = "vgi.db";
    static final String PHOTO_PREFIX = "photos/";

    private BackupArchive() { }

    public static String validatePassword(String password, String repeat) {
        if (password == null || password.length() < MIN_PASSWORD) {
            return "Use a password of at least " + MIN_PASSWORD + " characters.";
        }
        if (repeat != null && !repeat.equals(password)) return "The two passwords do not match.";
        return null;
    }

    /** Looks at the first bytes of a stream that supports mark/reset. */
    public static Kind detect(InputStream in) throws IOException {
        in.mark(32);
        byte[] head = new byte[16];
        int n = 0, r;
        while (n < head.length && (r = in.read(head, n, head.length - n)) > 0) n += r;
        in.reset();
        if (n >= 16 && Arrays.equals(head, SQLITE)) return Kind.SQLITE;
        if (n >= 8 && Arrays.equals(Arrays.copyOf(head, 8), MAGIC)) return Kind.ENCRYPTED;
        if (n >= 4 && head[0] == 'P' && head[1] == 'K' && head[2] == 3 && head[3] == 4) return Kind.ARCHIVE;
        return Kind.UNKNOWN;
    }

    // ---- Writing ----

    /**
     * Writes a portable copy of {@code db} and the photos in {@code photosZip} (may be null) to
     * {@code out}, encrypted when {@code password} is not null. Closes {@code out}.
     */
    public static void pack(File db, File photosZip, OutputStream out, char[] password) throws IOException {
        OutputStream target = out;
        if (password != null) {
            byte[] salt = random(16), iv = random(12);
            out.write(MAGIC);
            out.write(salt);
            out.write(intBytes(ITERATIONS));
            out.write(iv);
            try {
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), new GCMParameterSpec(128, iv));
                target = new CipherOutputStream(out, c);
            } catch (GeneralSecurityException e) {
                throw new IOException("Encryption is not available on this device.", e);
            }
        }
        try (ZipOutputStream zip = new ZipOutputStream(target)) {
            zip.putNextEntry(new ZipEntry(DB_ENTRY));
            try (InputStream in = new FileInputStream(db)) {
                copy(in, zip);
            }
            zip.closeEntry();
            if (photosZip != null && photosZip.isFile()) {
                try (ZipInputStream photos = new ZipInputStream(new FileInputStream(photosZip))) {
                    ZipEntry e;
                    while ((e = photos.getNextEntry()) != null) {
                        if (e.isDirectory() || !safeName(e.getName())) continue;
                        zip.putNextEntry(new ZipEntry(PHOTO_PREFIX + e.getName()));
                        copy(photos, zip);
                        zip.closeEntry();
                    }
                }
            }
        }
    }

    /** Puts every file of {@code dir} (not sub-folders) into a ZIP at {@code target}; returns how many. */
    public static int zipDir(File dir, File target) throws IOException {
        File[] files = dir == null ? null : dir.listFiles(File::isFile);
        if (files == null || files.length == 0) return 0;
        int n = 0;
        try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(target))) {
            for (File f : files) {
                if (!safeName(f.getName()) || f.getName().endsWith(".tmp")) continue;
                zip.putNextEntry(new ZipEntry(f.getName()));
                try (InputStream in = new FileInputStream(f)) {
                    copy(in, zip);
                }
                zip.closeEntry();
                n++;
            }
        }
        return n;
    }

    /** Extracts a flat ZIP made by {@link #zipDir} into {@code dir}; returns how many files. */
    public static int unzipTo(File zipFile, File dir) throws IOException {
        int n = 0;
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        try (ZipInputStream zip = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (e.isDirectory() || !safeName(e.getName())) continue;
                try (OutputStream out = new FileOutputStream(new File(dir, e.getName()))) {
                    copy(zip, out);
                }
                n++;
            }
        }
        return n;
    }

    // ---- Reading ----

    /**
     * Reads a file chosen by the user: a plain database, an archive or an encrypted archive. Writes
     * the database to {@code dbTarget} and any photos into a flat ZIP at {@code photosTarget}.
     * @return the number of photos found
     * @throws WrongPasswordException when the file is encrypted and the password is missing or wrong
     */
    public static int unpack(InputStream raw, char[] password, File dbTarget, File photosTarget) throws IOException {
        InputStream in = raw.markSupported() ? raw : new BufferedInputStream(raw);
        Kind kind = detect(in);
        if (kind == Kind.SQLITE) {
            try (OutputStream out = new FileOutputStream(dbTarget)) {
                copy(in, out);
            }
            return 0;
        }
        if (kind == Kind.UNKNOWN) throw new IOException("This is not a VGI backup.");
        InputStream zipSource = in;
        if (kind == Kind.ENCRYPTED) {
            if (password == null) throw new WrongPasswordException("This copy is locked with a password.");
            DataInputStream d = new DataInputStream(in);
            byte[] magic = new byte[8], salt = new byte[16], iv = new byte[12];
            d.readFully(magic);
            d.readFully(salt);
            int iterations = d.readInt();
            d.readFully(iv);
            if (iterations < 1000 || iterations > 10_000_000) throw new IOException("This backup file is damaged.");
            try {
                Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
                c.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), new GCMParameterSpec(128, iv));
                // GCM checks the whole file before releasing it, so the plain ZIP is buffered first.
                byte[] plain;
                try (CipherInputStream ci = new CipherInputStream(d, c)) {
                    java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
                    copy(ci, buf);
                    plain = buf.toByteArray();
                }
                if (plain.length < 4) throw new WrongPasswordException("Wrong password, or the file was changed or damaged.");
                zipSource = new java.io.ByteArrayInputStream(plain);
            } catch (GeneralSecurityException e) {
                throw new IOException("Encryption is not available on this device.", e);
            } catch (WrongPasswordException e) {
                throw e;
            } catch (IOException e) {
                throw new WrongPasswordException("Wrong password, or the file was changed or damaged.");
            }
        }
        boolean db = false;
        int photos = 0;
        ZipOutputStream photoZip = null;
        try (ZipInputStream zip = new ZipInputStream(zipSource)) {
            ZipEntry e;
            while ((e = zip.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                if (DB_ENTRY.equals(e.getName())) {
                    try (OutputStream out = new FileOutputStream(dbTarget)) {
                        copy(zip, out);
                    }
                    db = true;
                } else if (e.getName().startsWith(PHOTO_PREFIX) && safeName(e.getName().substring(PHOTO_PREFIX.length()))) {
                    if (photoZip == null) photoZip = new ZipOutputStream(new FileOutputStream(photosTarget));
                    photoZip.putNextEntry(new ZipEntry(e.getName().substring(PHOTO_PREFIX.length())));
                    copy(zip, photoZip);
                    photoZip.closeEntry();
                    photos++;
                }
            }
        } finally {
            if (photoZip != null) photoZip.close();
        }
        if (!db) throw new IOException("The file holds no VGI database.");
        return photos;
    }

    public static class WrongPasswordException extends IOException {
        public WrongPasswordException(String message) { super(message); }
    }

    // ---- Helpers ----

    /** A plain file name: no folders, no "..", nothing that could write outside the target folder. */
    static boolean safeName(String name) {
        return name != null && !name.isEmpty() && name.length() <= 120 && !name.contains("/") && !name.contains("\\")
                && !name.contains("..") && !name.startsWith(".");
    }

    private static SecretKeySpec key(char[] password, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, 256);
        try {
            byte[] k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
            return new SecretKeySpec(k, "AES");
        } finally {
            spec.clearPassword();
        }
    }

    private static byte[] random(int n) {
        byte[] b = new byte[n];
        new SecureRandom().nextBytes(b);
        return b;
    }

    private static byte[] intBytes(int v) {
        return new byte[]{(byte) (v >>> 24), (byte) (v >>> 16), (byte) (v >>> 8), (byte) v};
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }
}
