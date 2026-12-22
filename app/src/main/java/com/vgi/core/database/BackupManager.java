package com.vgi.core.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Local backup and recovery (FR-034). Backups go to the app's external files directory
 * (Android/data/com.vgi/files/backups), which needs no storage permission and can be copied
 * to removable storage over USB. Every backup is checked with PRAGMA integrity_check and
 * fingerprinted with SHA-256. Must be called off the main thread.
 */
public class BackupManager {

    private final Context context;

    public BackupManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public File backupDir() {
        File base = context.getExternalFilesDir(null);
        if (base == null) base = context.getFilesDir();
        File dir = new File(base, "backups");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Cannot create " + dir);
        return dir;
    }

    /** File names of automatic backups start with this; only these are ever deleted by the app. */
    public static final String AUTO_PREFIX = "vgi-auto-";
    /** Automatic backups kept; older ones are removed after each new one. */
    public static final int AUTO_KEEP = 5;

    public File createBackup() throws IOException {
        return createBackup(false);
    }

    /** @param automatic true for a scheduled backup: named {@link #AUTO_PREFIX}… and recorded as AUTO_BACKUP. */
    public File createBackup(boolean automatic) throws IOException {
        File dbFile = context.getDatabasePath(VgiDatabaseHelper.DB_NAME);
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File target = new File(backupDir(), (automatic ? AUTO_PREFIX : "vgi-") + stamp + ".db");
        synchronized (VgiDatabaseHelper.class) {
            // Closing flushes any WAL content into the main file so a plain copy is consistent.
            VgiDatabaseHelper.reset();
            copy(dbFile, target);
        }
        String problem = verify(target);
        if (problem != null) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            throw new IOException("Backup failed verification: " + problem);
        }
        // Growth photos are files, not database rows: they are kept in a ZIP beside the database copy.
        File photos = photosFor(target);
        try {
            if (BackupArchive.zipDir(photoDir(), photos) == 0) {
                //noinspection ResultOfMethodCallIgnored
                photos.delete();
            }
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            photos.delete();
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            throw new IOException("The photos could not be backed up: " + e.getMessage(), e);
        }
        record(automatic ? "AUTO_BACKUP" : "BACKUP", target);
        if (automatic) pruneAutomatic(AUTO_KEEP);
        return target;
    }

    /** The ZIP of growth photos that belongs to a backup; it may not exist. */
    public File photosFor(File backup) {
        return new File(backup.getParentFile(), backup.getName().replaceFirst("\\.db$", "") + ".photos.zip");
    }

    private File photoDir() {
        return new File(context.getFilesDir(), "photos");
    }

    /** Writes a portable copy (database and photos) of a backup, locked when a password is given. */
    public void export(File backup, OutputStream out, char[] password) throws IOException {
        BackupArchive.pack(backup, photosFor(backup), out, password);
    }

    /** Deletes automatic backups beyond the newest {@code keep}. Manual and imported backups are never touched. */
    public int pruneAutomatic(int keep) {
        int kept = 0, deleted = 0;
        for (File f : listBackups()) {
            if (!f.getName().startsWith(AUTO_PREFIX)) continue;
            if (kept < keep) kept++;
            else if (f.delete()) {
                deleted++;
                //noinspection ResultOfMethodCallIgnored
                photosFor(f).delete();
            }
        }
        return deleted;
    }

    /** The newest automatic backup, or null. */
    public File lastAutomatic() {
        for (File f : listBackups()) if (f.getName().startsWith(AUTO_PREFIX)) return f;
        return null;
    }

    /**
     * Copies a database chosen by the user (from an SD card, USB drive or Downloads) into the backup folder
     * and checks it, so it can then be restored like any other backup. An invalid file is removed again.
     */
    public File importBackup(InputStream in, char[] password) throws IOException {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File target = new File(backupDir(), "vgi-imported-" + stamp + ".db");
        File photos = photosFor(target);
        try {
            BackupArchive.unpack(in, password, target, photos);
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            //noinspection ResultOfMethodCallIgnored
            photos.delete();
            throw e;
        }
        String problem = verify(target);
        if (problem != null) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            //noinspection ResultOfMethodCallIgnored
            photos.delete();
            throw new IOException("This file cannot be restored: " + problem);
        }
        return target;
    }

    /** Lists backups, newest first. */
    public List<File> listBackups() {
        File[] files = backupDir().listFiles((d, name) -> name.endsWith(".db"));
        List<File> out = new ArrayList<>();
        if (files != null) {
            Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            out.addAll(Arrays.asList(files));
        }
        return out;
    }

    public void restore(File backup) throws IOException {
        String problem = verify(backup);
        if (problem != null) throw new IOException("Backup is not valid: " + problem);
        File dbFile = context.getDatabasePath(VgiDatabaseHelper.DB_NAME);
        synchronized (VgiDatabaseHelper.class) {
            VgiDatabaseHelper.reset();
            //noinspection ResultOfMethodCallIgnored
            new File(dbFile.getPath() + "-wal").delete();
            //noinspection ResultOfMethodCallIgnored
            new File(dbFile.getPath() + "-shm").delete();
            copy(backup, dbFile);
        }
        // Photos come back with the database when the backup has them; otherwise the current ones stay.
        File photos = photosFor(backup);
        if (photos.isFile()) {
            File dir = photoDir();
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
                f.delete();
            BackupArchive.unzipTo(photos, dir);
        }
        record("RESTORE", backup);
    }

    /** @return null if the file is a usable VGI database, otherwise a reason. */
    public static String verify(File file) {
        if (!file.isFile() || file.length() == 0) return "file is missing or empty";
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(file.getPath(), null, SQLiteDatabase.OPEN_READONLY);
            if (db.getVersion() > VgiDatabaseHelper.DB_VERSION) return "made by a newer version of VGI";
            try (Cursor c = db.rawQuery("PRAGMA integrity_check", null)) {
                if (!c.moveToFirst() || !"ok".equalsIgnoreCase(c.getString(0))) return "integrity check failed";
            }
            try (Cursor c = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name='vegetable_species'", null)) {
                if (!c.moveToFirst()) return "not a VGI database";
            }
            return null;
        } catch (RuntimeException e) {
            return e.getMessage();
        } finally {
            if (db != null) db.close();
        }
    }

    private void record(String action, File file) {
        ContentValues v = new ContentValues();
        v.put("action", action);
        v.put("file_path", file.getAbsolutePath());
        v.put("size_bytes", file.length());
        v.put("sha256", sha256(file));
        v.put("created_at", System.currentTimeMillis());
        VgiDatabaseHelper.getInstance(context).getWritableDatabase().insert("backup_history", null, v);
    }

    static String sha256(File file) {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (IOException | NoSuchAlgorithmException e) {
            return null;
        }
    }

    private static void copy(File from, File to) throws IOException {
        File tmp = new File(to.getPath() + ".tmp");
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.flush();
        }
        if (to.exists() && !to.delete()) throw new IOException("Cannot replace " + to);
        if (!tmp.renameTo(to)) throw new IOException("Cannot write " + to);
    }
}
