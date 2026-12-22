package com.vgi.core.export;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;

import com.vgi.domain.report.Report;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/**
 * Renders a {@link Report} to PDF with Android's built-in PdfDocument (no library, works offline).
 * A4, landscape when a table has more than six columns. Header rows repeat on each page.
 */
public final class PdfReportWriter {
    private PdfReportWriter() { }

    private static final float MARGIN = 36, ROW_H = 16, HEADER_H = 18;
    private static final int GREEN = Color.rgb(0x1B, 0x5E, 0x20), HEAD_BG = Color.rgb(0xE3, 0xF1, 0xE4),
            STRIPE = Color.rgb(0xF6, 0xF8, 0xF6), GREY = Color.rgb(0x60, 0x60, 0x60), LINE = Color.rgb(0xCF, 0xD8, 0xCF);

    private static final class State {
        PdfDocument doc;
        PdfDocument.Page page;
        Canvas c;
        float y;
        int number;
        float width, height;
        String title;
    }

    public static void write(Report r, OutputStream out) throws IOException {
        State s = new State();
        boolean landscape = r.widestTable() > 6;
        s.width = landscape ? 842 : 595;
        s.height = landscape ? 595 : 842;
        s.title = r.title;
        s.doc = new PdfDocument();
        try {
            newPage(s);
            Paint title = paint(18, true, GREEN);
            s.c.drawText(r.title, MARGIN, s.y + 14, title);
            s.y += 26;
            Paint meta = paint(9, false, GREY);
            for (String m : r.meta) {
                s.c.drawText(m, MARGIN, s.y + 9, meta);
                s.y += 13;
            }
            s.y += 8;
            for (Report.Table t : r.tables) table(s, t);
            finishPage(s);
            s.doc.writeTo(out);
        } finally {
            s.doc.close();
        }
    }

    private static Paint paint(float size, boolean bold, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(Typeface.create(Typeface.SANS_SERIF, bold ? Typeface.BOLD : Typeface.NORMAL));
        return p;
    }

    private static void newPage(State s) {
        s.number++;
        s.page = s.doc.startPage(new PdfDocument.PageInfo.Builder((int) s.width, (int) s.height, s.number).create());
        s.c = s.page.getCanvas();
        s.y = MARGIN;
    }

    private static void finishPage(State s) {
        Paint foot = paint(8, false, GREY);
        float fy = s.height - MARGIN / 2;
        s.c.drawText("VGI · " + s.title + " · generated offline on this device", MARGIN, fy, foot);
        foot.setTextAlign(Paint.Align.RIGHT);
        s.c.drawText("Page " + s.number, s.width - MARGIN, fy, foot);
        s.doc.finishPage(s.page);
    }

    private static float bottom(State s) { return s.height - MARGIN - 6; }

    private static String cell(Object v) {
        if (v == null) return "";
        if (v instanceof Number) return number(((Number) v).doubleValue());
        return v.toString().replace('\n', ' ');
    }

    /**
     * At most two decimals and no padding zeros: 6, 8.5, 4.25. Values the report already rounded
     * (29.4 %) are not shown with precision they do not have (29.40).
     */
    static String number(double d) {
        if (Double.isNaN(d) || Double.isInfinite(d)) return "";
        double r = Math.round(d * 100) / 100.0;
        int decimals = r == Math.rint(r) ? 0 : Math.abs(r * 10 - Math.rint(r * 10)) < 1e-9 ? 1 : 2;
        if (r == 0) r = 0; // no "-0"
        return String.format(Locale.getDefault(), "%,." + decimals + "f", r);
    }

    private static void table(State s, Report.Table t) {
        Paint name = paint(12, true, GREEN), head = paint(9, true, Color.BLACK), body = paint(9, false, Color.BLACK);
        Paint fill = new Paint(), line = new Paint();
        line.setColor(LINE);
        line.setStrokeWidth(0.6f);

        // Keep a table title with at least its header and two rows.
        if (s.y + 20 + HEADER_H + 2 * ROW_H > bottom(s)) { finishPage(s); newPage(s); }
        s.c.drawText(t.name, MARGIN, s.y + 12, name);
        s.y += 20;

        int n = t.headers.length;
        float avail = s.width - 2 * MARGIN;
        float[] w = new float[n];
        boolean[] numeric = new boolean[n];
        float total = 0;
        for (int i = 0; i < n; i++) {
            float m = head.measureText(t.headers[i]);
            boolean allNum = true, anyNum = false; // an all-empty column (e.g. Notes) stays left-aligned
            for (Object[] row : t.rows) {
                m = Math.max(m, body.measureText(cell(row[i])));
                if (row[i] instanceof Number) anyNum = true;
                else if (row[i] != null) allNum = false;
            }
            numeric[i] = allNum && anyNum;
            w[i] = Math.min(m, 220) + 10;
            total += w[i];
        }
        for (int i = 0; i < n; i++) w[i] = w[i] / total * avail; // stretch or shrink to page width

        header(s, t, w, numeric, head, fill, line);
        if (t.rows.isEmpty()) {
            s.c.drawText(t.emptyText, MARGIN + 4, s.y + 11, paint(9, false, GREY));
            s.y += ROW_H + 10;
            return;
        }
        for (int r = 0; r < t.rows.size(); r++) {
            if (s.y + ROW_H > bottom(s)) {
                finishPage(s);
                newPage(s);
                header(s, t, w, numeric, head, fill, line);
            }
            if (r % 2 == 1) {
                fill.setColor(STRIPE);
                s.c.drawRect(MARGIN, s.y, MARGIN + avail, s.y + ROW_H, fill);
            }
            float x = MARGIN;
            Object[] row = t.rows.get(r);
            for (int i = 0; i < n; i++) {
                text(s.c, cell(row[i]), x, s.y + 11.5f, w[i], numeric[i], body);
                x += w[i];
            }
            s.y += ROW_H;
            s.c.drawLine(MARGIN, s.y, MARGIN + avail, s.y, line);
        }
        s.y += 14;
    }

    private static void header(State s, Report.Table t, float[] w, boolean[] numeric, Paint head, Paint fill, Paint line) {
        float avail = s.width - 2 * MARGIN;
        fill.setColor(HEAD_BG);
        s.c.drawRect(MARGIN, s.y, MARGIN + avail, s.y + HEADER_H, fill);
        float x = MARGIN;
        for (int i = 0; i < w.length; i++) {
            text(s.c, t.headers[i], x, s.y + 12.5f, w[i], numeric[i], head);
            x += w[i];
        }
        s.y += HEADER_H;
        s.c.drawLine(MARGIN, s.y, MARGIN + avail, s.y, line);
    }

    /** Draws text in a cell, cut with an ellipsis if it does not fit. */
    private static void text(Canvas c, String s, float x, float baseline, float width, boolean right, Paint p) {
        float pad = 4, room = width - 2 * pad;
        if (p.measureText(s) > room) {
            int keep = p.breakText(s, true, room - p.measureText("…"), null);
            s = s.substring(0, Math.max(0, keep)) + "…";
        }
        if (right) {
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(s, x + width - pad, baseline, p);
            p.setTextAlign(Paint.Align.LEFT);
        } else {
            c.drawText(s, x + pad, baseline, p);
        }
    }
}
