package com.vgi.core.export;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.text.TextUtils;
import android.text.TextPaint;

import com.google.zxing.common.BitMatrix;
import com.vgi.core.utilities.Formats;
import com.vgi.domain.models.QrTarget;
import com.vgi.domain.usecases.QrCodes;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** FR-033 QR label images and printable label sheets, made on the phone. */
public final class QrLabels {

    // A4 in PostScript points; 3 × 5 labels of about 6.3 × 5.5 cm each.
    private static final int PAGE_W = 595, PAGE_H = 842, MARGIN = 28, COLS = 3, ROWS = 5;

    private QrLabels() { }

    /** A black-on-white QR image {@code px} pixels square. */
    public static Bitmap bitmap(String payload, int px) {
        BitMatrix m = QrCodes.encode(payload, px);
        int w = m.getWidth(), h = m.getHeight();
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) pixels[y * w + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888);
    }

    /** A PNG of one label (QR code and its name) in the shareable reports folder, replacing the previous one. */
    public static File png(Context c, QrTarget t) throws IOException {
        File dir = new File(ReportFiles.dir(c), "shared");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
            f.delete();
        int size = 600, text = 150;
        Bitmap out = Bitmap.createBitmap(size, size + text, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(bitmap(QrCodes.payload(t.kind, t.id), size), 0, 0, null);
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(34);
        canvas.drawText(TextUtils.ellipsize(t.title, p, size - 40, TextUtils.TruncateAt.END).toString(), size / 2f, size + 40, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(24);
        p.setColor(Color.DKGRAY);
        canvas.drawText(TextUtils.ellipsize(t.subtitle == null ? "" : t.subtitle, p, size - 40, TextUtils.TruncateAt.END).toString(),
                size / 2f, size + 82, p);
        canvas.drawText(t.kind.label + " · " + QrCodes.payload(t.kind, t.id), size / 2f, size + 120, p);
        File f = new File(dir, "vgi_label_" + t.kind.code + t.id + ".png");
        try (OutputStream o = new FileOutputStream(f)) {
            out.compress(Bitmap.CompressFormat.PNG, 100, o);
        }
        return f;
    }

    /** A PDF sheet of labels, 15 to an A4 page, saved with the reports so it can be printed or shared later. */
    public static File sheet(Context c, List<QrTarget> targets, String what) throws IOException {
        if (targets.isEmpty()) throw new IOException("There is nothing to print.");
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(new Date());
        String slug = what.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        File target = new File(ReportFiles.dir(c), "vgi_labels_" + slug + "_" + stamp + ".pdf");
        File tmp = new File(target.getPath() + ".part");

        PdfDocument doc = new PdfDocument();
        float cellW = (PAGE_W - 2f * MARGIN) / COLS, cellH = (PAGE_H - 2f * MARGIN - 16) / ROWS;
        Paint cut = new Paint();
        cut.setColor(Color.LTGRAY);
        cut.setStyle(Paint.Style.STROKE);
        cut.setStrokeWidth(0.5f);
        cut.setPathEffect(new android.graphics.DashPathEffect(new float[]{3, 3}, 0));
        Paint black = new Paint();
        black.setColor(Color.BLACK);
        TextPaint title = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(9);
        title.setTextAlign(Paint.Align.CENTER);
        TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        small.setTextSize(7);
        small.setColor(Color.DKGRAY);
        small.setTextAlign(Paint.Align.CENTER);
        TextPaint head = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        head.setTextSize(8);
        head.setColor(Color.GRAY);

        int perPage = COLS * ROWS, pages = (targets.size() + perPage - 1) / perPage;
        try {
            for (int pg = 0; pg < pages; pg++) {
                PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pg + 1).create());
                Canvas cv = page.getCanvas();
                cv.drawText("VGI labels · " + what + " · printed " + Formats.date(Formats.todayEpochDay())
                        + " · page " + (pg + 1) + " of " + pages + " · cut along the dashed lines", MARGIN, MARGIN, head);
                for (int i = 0; i < perPage; i++) {
                    int n = pg * perPage + i;
                    if (n >= targets.size()) break;
                    QrTarget t = targets.get(n);
                    float x = MARGIN + (i % COLS) * cellW, y = MARGIN + 16 + (i / COLS) * cellH;
                    cv.drawRect(x, y, x + cellW, y + cellH, cut);
                    // Draw each module as a square, so the code stays sharp at any print size.
                    BitMatrix m = QrCodes.encode(QrCodes.payload(t.kind, t.id), 0);
                    float qr = 96, module = qr / m.getWidth(), qx = x + (cellW - qr) / 2, qy = y + 8;
                    for (int my = 0; my < m.getHeight(); my++) {
                        for (int mx = 0; mx < m.getWidth(); mx++) {
                            if (m.get(mx, my)) {
                                cv.drawRect(qx + mx * module, qy + my * module, qx + (mx + 1) * module, qy + (my + 1) * module, black);
                            }
                        }
                    }
                    float cx = x + cellW / 2, ty = qy + qr + 12, room = cellW - 12;
                    cv.drawText(TextUtils.ellipsize(t.title, title, room, TextUtils.TruncateAt.END).toString(), cx, ty, title);
                    cv.drawText(TextUtils.ellipsize(t.subtitle == null ? "" : t.subtitle, small, room,
                            TextUtils.TruncateAt.END).toString(), cx, ty + 10, small);
                    cv.drawText(t.kind.label + " · " + QrCodes.payload(t.kind, t.id), cx, ty + 19, small);
                }
                doc.finishPage(page);
            }
            try (OutputStream o = new FileOutputStream(tmp)) {
                doc.writeTo(o);
            }
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        } finally {
            doc.close();
        }
        if (!tmp.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("Could not save " + target.getName());
        }
        return target;
    }
}
