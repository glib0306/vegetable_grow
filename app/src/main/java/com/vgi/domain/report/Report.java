package com.vgi.domain.report;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A finished report (FR-032): a title, a few lines of context, and tables. Cells are either
 * {@link Number} (written as numbers in CSV/XLSX) or String. Null means an empty cell.
 */
public class Report {

    public static class Table {
        public final String name;
        public final String[] headers;
        public final List<Object[]> rows = new ArrayList<>();
        /** Shown when the table has no rows. */
        public String emptyText = "No records.";

        public Table(String name, String... headers) {
            this.name = name;
            this.headers = headers;
        }

        public Table row(Object... cells) {
            if (cells.length != headers.length) {
                throw new IllegalArgumentException(name + ": expected " + headers.length + " cells, got " + cells.length);
            }
            rows.add(Arrays.copyOf(cells, cells.length));
            return this;
        }
    }

    public final String title;
    /** e.g. "Generated 2026-12-20", "Period: all time", "Units: metric". */
    public final List<String> meta = new ArrayList<>();
    public final List<Table> tables = new ArrayList<>();

    public Report(String title) { this.title = title; }

    public Table table(String name, String... headers) {
        Table t = new Table(name, headers);
        tables.add(t);
        return t;
    }

    public int widestTable() {
        int w = 0;
        for (Table t : tables) w = Math.max(w, t.headers.length);
        return w;
    }
}
