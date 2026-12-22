package com.vgi.core.export;

import com.vgi.domain.report.Report;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * RFC 4180 CSV. Tables follow each other, each introduced by its name and separated by a blank
 * line. Starts with a UTF-8 byte-order mark so spreadsheet apps read "m²" and "°C" correctly.
 */
public final class CsvWriter {
    private CsvWriter() { }

    public static void write(Report r, OutputStream out) throws IOException {
        Writer w = new OutputStreamWriter(out, StandardCharsets.UTF_8);
        w.write('﻿');
        line(w, new Object[]{r.title});
        for (String m : r.meta) line(w, new Object[]{m});
        for (Report.Table t : r.tables) {
            w.write("\r\n");
            line(w, new Object[]{t.name});
            line(w, t.headers);
            for (Object[] row : t.rows) line(w, row);
        }
        w.flush();
    }

    private static void line(Writer w, Object[] cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) w.write(',');
            w.write(escape(cells[i]));
        }
        w.write("\r\n");
    }

    static String escape(Object cell) {
        if (cell == null) return "";
        String s = cell instanceof Number ? XlsxWriter.number((Number) cell) : cell.toString();
        // Cells starting with = + - @ are formulas to spreadsheet apps; prefix text ones with '.
        if (!(cell instanceof Number) && !s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return '"' + s.replace("\"", "\"\"") + '"';
        }
        return s;
    }
}
