package com.vgi.core.export;

import android.content.Context;

import com.vgi.domain.report.Report;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Writes reports into the app's own "reports" folder (no storage permission needed) and lists them. */
public final class ReportFiles {

    public enum Format {
        PDF("pdf", "application/pdf"),
        CSV("csv", "text/csv"),
        XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

        public final String extension, mime;

        Format(String extension, String mime) {
            this.extension = extension;
            this.mime = mime;
        }

        public static Format of(File f) {
            String n = f.getName().toLowerCase(Locale.ROOT);
            for (Format x : values()) if (n.endsWith("." + x.extension)) return x;
            return null;
        }
    }

    private ReportFiles() { }

    public static File dir(Context c) {
        File base = c.getExternalFilesDir(null);
        File d = new File(base != null ? base : c.getFilesDir(), "reports");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    /** Writes to a temporary file first, so a failure never leaves a half-written report behind. */
    public static File write(Context c, Report r, String slug, Format format) throws IOException {
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(new Date());
        File target = new File(dir(c), "vgi_" + slug + "_" + stamp + "." + format.extension);
        File tmp = new File(target.getPath() + ".part");
        try (OutputStream out = new FileOutputStream(tmp)) {
            switch (format) {
                case PDF: PdfReportWriter.write(r, out); break;
                case CSV: CsvWriter.write(r, out); break;
                default: XlsxWriter.write(r, out);
            }
        } catch (IOException | RuntimeException e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw e;
        }
        if (!tmp.renameTo(target)) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            throw new IOException("Could not save " + target.getName());
        }
        return target;
    }

    /** Saved reports, newest first. */
    public static List<File> list(Context c) {
        File[] files = dir(c).listFiles((d, n) -> !n.endsWith(".part") && Format.of(new File(n)) != null);
        List<File> l = new ArrayList<>(files == null ? new ArrayList<>() : Arrays.asList(files));
        l.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return l;
    }
}
