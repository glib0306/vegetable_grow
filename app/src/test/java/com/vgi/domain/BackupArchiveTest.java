package com.vgi.domain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.vgi.core.database.BackupArchive;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class BackupArchiveTest {

    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    private File fakeDb() throws IOException {
        File db = tmp.newFile("vgi-1.db");
        byte[] head = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);
        byte[] body = new byte[5000];
        for (int i = 0; i < body.length; i++) body[i] = (byte) (i * 31);
        try (FileOutputStream out = new FileOutputStream(db)) {
            out.write(head);
            out.write(body);
        }
        return db;
    }

    private File photosZip() throws IOException {
        File dir = tmp.newFolder("photos");
        Files.write(new File(dir, "photo_a.jpg").toPath(), new byte[]{1, 2, 3});
        Files.write(new File(dir, "photo_b.jpg").toPath(), new byte[]{4, 5});
        File zip = tmp.newFile("vgi-1.photos.zip");
        assertEquals(2, BackupArchive.zipDir(dir, zip));
        return zip;
    }

    private static BackupArchive.Kind kind(byte[] data) throws IOException {
        return BackupArchive.detect(new BufferedInputStream(new ByteArrayInputStream(data)));
    }

    @Test
    public void plainAndLockedCopiesRoundTrip() throws IOException {
        File db = fakeDb(), photos = photosZip();
        for (char[] password : new char[][]{null, "correct horse".toCharArray()}) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            BackupArchive.pack(db, photos, out, password == null ? null : password.clone());
            byte[] copy = out.toByteArray();
            assertEquals(password == null ? BackupArchive.Kind.ARCHIVE : BackupArchive.Kind.ENCRYPTED, kind(copy));

            File dbOut = tmp.newFile(), photosOut = new File(tmp.getRoot(), "p" + System.nanoTime() + ".zip");
            int n = BackupArchive.unpack(new ByteArrayInputStream(copy), password, dbOut, photosOut);
            assertEquals(2, n);
            assertArrayEquals(Files.readAllBytes(db.toPath()), Files.readAllBytes(dbOut.toPath()));
            File restored = tmp.newFolder();
            assertEquals(2, BackupArchive.unzipTo(photosOut, restored));
            assertArrayEquals(new byte[]{4, 5}, Files.readAllBytes(new File(restored, "photo_b.jpg").toPath()));
        }
    }

    @Test
    public void lockedCopyRefusesWrongOrMissingPasswordAndTampering() throws IOException {
        File db = fakeDb();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupArchive.pack(db, null, out, "correct horse".toCharArray());
        byte[] copy = out.toByteArray();
        // The database must not be readable in the locked file.
        assertFalse(new String(copy, StandardCharsets.ISO_8859_1).contains("SQLite format 3"));
        for (char[] pw : new char[][]{null, "wrong password".toCharArray()}) {
            try {
                BackupArchive.unpack(new ByteArrayInputStream(copy), pw, tmp.newFile(), new File(tmp.getRoot(), "x.zip"));
                fail("opened with " + (pw == null ? "no" : "a wrong") + " password");
            } catch (BackupArchive.WrongPasswordException expected) {
                // ok
            }
        }
        copy[copy.length / 2] ^= 1;   // one changed bit
        try {
            BackupArchive.unpack(new ByteArrayInputStream(copy), "correct horse".toCharArray(), tmp.newFile(),
                    new File(tmp.getRoot(), "y.zip"));
            fail("opened a changed file");
        } catch (BackupArchive.WrongPasswordException expected) {
            // ok
        }
    }

    @Test
    public void plainDatabaseAndJunk() throws IOException {
        File db = fakeDb();
        byte[] raw = Files.readAllBytes(db.toPath());
        assertEquals(BackupArchive.Kind.SQLITE, kind(raw));
        File dbOut = tmp.newFile();
        assertEquals(0, BackupArchive.unpack(new ByteArrayInputStream(raw), null, dbOut, new File(tmp.getRoot(), "z.zip")));
        assertArrayEquals(raw, Files.readAllBytes(dbOut.toPath()));
        assertEquals(BackupArchive.Kind.UNKNOWN, kind("hello world, not a backup".getBytes(StandardCharsets.US_ASCII)));
        try {
            BackupArchive.unpack(new ByteArrayInputStream("hello world, not a backup".getBytes(StandardCharsets.US_ASCII)),
                    null, tmp.newFile(), new File(tmp.getRoot(), "w.zip"));
            fail();
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("not a VGI backup"));
        }
        assertNotNull(BackupArchive.validatePassword("short", null));
        assertNotNull(BackupArchive.validatePassword("long enough", "different"));
        assertNull(BackupArchive.validatePassword("long enough", "long enough"));
    }
}
