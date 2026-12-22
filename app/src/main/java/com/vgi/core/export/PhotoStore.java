package com.vgi.core.export;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * FR-017 growth photos, kept in the app's private storage. Every photo is decoded and saved again as a
 * JPEG of at most {@link #MAX_SIDE} pixels: this keeps storage small and drops the original's metadata,
 * including any GPS position.
 */
public final class PhotoStore {

    public static final int MAX_SIDE = 1600;

    private PhotoStore() { }

    public static File dir(Context c) {
        File d = new File(c.getFilesDir(), "photos");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    /** A temporary file for the camera app to write into. */
    public static File cameraTarget(Context c) {
        return new File(dir(c), "camera.tmp");
    }

    public static File file(Context c, String name) {
        return new File(dir(c), name);
    }

    /** Copies a picture into the store and returns the new file's name. */
    public static String importImage(Context c, Uri source) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(source)) {
            if (in == null) throw new IOException("The picture cannot be read.");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0) throw new IOException("The chosen file is not a picture VGI can read.");
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (o.inSampleSize * 2) >= MAX_SIDE) o.inSampleSize *= 2;
        Bitmap b;
        try (InputStream in = c.getContentResolver().openInputStream(source)) {
            b = BitmapFactory.decodeStream(in, null, o);
        }
        if (b == null) throw new IOException("The chosen file is not a picture VGI can read.");
        int rotation = 0;
        try (InputStream in = c.getContentResolver().openInputStream(source)) {
            if (in != null) rotation = new ExifInterface(in).getRotationDegrees();
        } catch (IOException | RuntimeException ignored) {
            // No orientation information: keep the picture as it is.
        }
        float scale = Math.min(1f, (float) MAX_SIDE / Math.max(b.getWidth(), b.getHeight()));
        if (scale < 1f || rotation != 0) {
            Matrix m = new Matrix();
            m.postScale(scale, scale);
            m.postRotate(rotation);
            Bitmap t = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
            if (t != b) b.recycle();
            b = t;
        }
        String name = "photo_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg";
        File target = file(c, name);
        try (OutputStream out = new FileOutputStream(target)) {
            if (!b.compress(Bitmap.CompressFormat.JPEG, 85, out)) throw new IOException("The picture could not be saved.");
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            target.delete();
            throw e;
        } finally {
            b.recycle();
        }
        return name;
    }

    /** A small version for lists. */
    public static Bitmap thumbnail(Context c, String name, int side) {
        File f = file(c, name);
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), bounds);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 1;
        while (Math.min(bounds.outWidth, bounds.outHeight) / (o.inSampleSize * 2) >= side) o.inSampleSize *= 2;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    public static void delete(Context c, String name) {
        //noinspection ResultOfMethodCallIgnored
        file(c, name).delete();
    }
}
