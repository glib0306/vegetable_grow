package com.vgi.domain.usecases;

import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvReading;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * FR-025 (part): readings exported by a data logger or a sensor app as CSV. The first row names the
 * columns; one column holds the date and time, and others are matched to measures by their names
 * (for example "Temperature", "RH %", "CO2 ppm", "pH", "EC"). Values outside a measure's range are
 * skipped and reported, never imported. Times are read as local time; no time-zone conversion is made.
 * Dates may be year-month-day, or day/month/year or month/day/year (two-digit years and AM/PM too);
 * which of the last two a file uses is found from a day above 12, or else asked of the user.
 */
public final class LoggerCsv {

    public static final int MAX_READINGS = 50_000;
    public static final String SOURCE = "CSV";

    /** How to read a date such as 03/04/2026. */
    public enum DateOrder { AUTO, DAY_FIRST, MONTH_FIRST }

    public static final class Result {
        /** Column index → measure, in file order. */
        public final Map<Integer, EnvMetric> columns = new LinkedHashMap<>();
        public final Map<Integer, String> headers = new LinkedHashMap<>();
        /** Temperature columns given in °F, converted to °C on reading. */
        public final java.util.Set<Integer> fahrenheit = new java.util.HashSet<>();
        public int timeColumn = -1;
        public final List<EnvReading> readings = new ArrayList<>();
        public int rows, skippedRows, skippedValues;
        public final List<String> problems = new ArrayList<>();
        public String error;
        public long firstDay = Long.MAX_VALUE, lastDay = Long.MIN_VALUE;
        /** The order used for dates such as 03/04/2026; AUTO when the file has none. */
        public DateOrder order = DateOrder.AUTO;
        /** True when such dates could be either order; parse again with DAY_FIRST or MONTH_FIRST. */
        public boolean needsOrder;
    }

    private LoggerCsv() { }

    /** The measure a column name stands for, or null. */
    static EnvMetric metricFor(String header) {
        String h = header.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9%²₂ ]", " ").trim();
        if (h.isEmpty()) return null;
        if (h.contains("co2") || h.contains("co₂") || h.contains("carbon")) return EnvMetric.CO2;
        if (h.contains("dew") || h.contains("battery") || h.contains("signal") || h.contains("vpd")) return null;
        if (h.contains("ppfd") || h.matches(".*\\bpar\\b.*")) return EnvMetric.PPFD;
        if (h.matches(".*\\bdli\\b.*")) return EnvMetric.DLI;
        if (h.contains("humid") || h.matches(".*\\brh\\b.*")) return EnvMetric.HUMIDITY;
        if (h.contains("moist") || h.contains("vwc")) return EnvMetric.SOIL_MOISTURE;
        if (h.matches(".*\\bph\\b.*")) return EnvMetric.PH;
        if (h.matches(".*\\bec\\b.*") || h.contains("conductiv")) return EnvMetric.EC;
        if (h.contains("wind") || h.contains("air speed") || h.contains("airflow")) return EnvMetric.AIR_SPEED;
        if (h.contains("level") && (h.contains("water") || h.contains("tank") || h.contains("reservoir"))) return EnvMetric.WATER_LEVEL;
        if (h.contains("temp")) {
            return h.contains("water") || h.contains("solution") || h.contains("nutrient") ? EnvMetric.WATER_TEMP : EnvMetric.AIR_TEMP;
        }
        return null;
    }

    /** "Temp (°F)", "Temperature F", "air_temp_f", "Fahrenheit". */
    static boolean isFahrenheit(String header) {
        String h = header.toLowerCase(Locale.ROOT);
        return h.contains("°f") || h.contains("fahrenheit") || h.contains("(f)") || h.contains("[f]")
                || h.matches(".*[ _]f$") || h.contains("deg f") || h.contains("degf");
    }

    static boolean isTimeHeader(String header) {
        String h = header.toLowerCase(Locale.ROOT);
        return h.contains("time") || h.contains("date") || h.equals("ts");
    }

    private static final Pattern ISO = Pattern.compile("^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})(?:[ T](\\d{1,2}):(\\d{2})(?::(\\d{2})(?:\\.\\d+)?)?)?\\s*(?:Z|[+-]\\d{2}:?\\d{2})?$");

    /** 20/12/2026 or 12/20/26, with an optional time such as 14:30, 2:30 PM or 02:30:05 pm. */
    private static final Pattern SLASHED = Pattern.compile("^(%d{1,2})[-/.](%d{1,2})[-/.](%d{4}|%d{2})(?:[ T,]+(%d{1,2}):(%d{2})(?::(%d{2})(?:%.%d+)?)?%s*([AaPp]%.?[Mm]%.?)?)?$".replace("%", "\\"));

    /** {epoch day, minute of day} for "2026-12-20 14:30", "2026/12/20T14:30:05" and similar; null if not a date. */
    static long[] parseTime(String s) {
        return parseTime(s, DateOrder.AUTO);
    }

    /** As above, also reading day/month/year or month/day/year in the given order (never with AUTO). */
    static long[] parseTime(String s, DateOrder order) {
        String t = s.trim();
        Matcher m = ISO.matcher(t);
        if (m.matches()) {
            return make(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
                    m.group(4), m.group(5), null);
        }
        if (order == DateOrder.AUTO) return null;
        m = SLASHED.matcher(t);
        if (!m.matches()) return null;
        int a = Integer.parseInt(m.group(1)), b = Integer.parseInt(m.group(2)), y = Integer.parseInt(m.group(3));
        if (m.group(3).length() == 2) y += 2000;
        return order == DateOrder.DAY_FIRST ? make(y, b, a, m.group(4), m.group(5), m.group(7))
                : make(y, a, b, m.group(4), m.group(5), m.group(7));
    }

    private static long[] make(int y, int mo, int d, String hour, String minute, String ampm) {
        if (mo < 1 || mo > 12 || d < 1 || d > 31) return null;
        int hh = hour == null ? 0 : Integer.parseInt(hour), mm = minute == null ? 0 : Integer.parseInt(minute);
        if (ampm != null) {
            if (hh < 1 || hh > 12) return null;
            boolean pm = Character.toLowerCase(ampm.charAt(0)) == 'p';
            hh = hh % 12 + (pm ? 12 : 0);
        }
        if (hh > 23 || mm > 59) return null;
        return new long[]{epochDay(y, mo, d), hh * 60L + mm};
    }

    /**
     * The order of the file's slashed dates: a first number above 12 means day first, a second one
     * above 12 month first. AUTO when no date tells (or the file has none); null when they disagree.
     */
    static DateOrder detectOrder(List<String> cells) {
        boolean dayFirst = false, monthFirst = false;
        for (String c : cells) {
            Matcher m = SLASHED.matcher(c.trim());
            if (!m.matches()) continue;
            if (Integer.parseInt(m.group(1)) > 12) dayFirst = true;
            if (Integer.parseInt(m.group(2)) > 12) monthFirst = true;
        }
        if (dayFirst && monthFirst) return null;
        return dayFirst ? DateOrder.DAY_FIRST : monthFirst ? DateOrder.MONTH_FIRST : DateOrder.AUTO;
    }

    static boolean hasSlashedDates(List<String> cells) {
        for (String c : cells) if (SLASHED.matcher(c.trim()).matches()) return true;
        return false;
    }

    /** Days since 1970-01-01 for a proleptic Gregorian date (no java.time on older Android). */
    static long epochDay(int y, int m, int d) {
        long yy = y - (m <= 2 ? 1 : 0);
        long era = Math.floorDiv(yy, 400);
        long yoe = yy - era * 400;
        long doy = (153L * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /** Splits one CSV line on commas or semicolons, honouring double quotes. */
    static List<String> split(String line, char sep) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; }
                else quoted = !quoted;
            } else if (c == sep && !quoted) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        out.add(cur.toString().trim());
        return out;
    }

    public static Result parse(Reader source, long locationId, long today) throws IOException {
        return parse(source, locationId, today, DateOrder.AUTO);
    }

    public static Result parse(Reader source, long locationId, long today, DateOrder order) throws IOException {
        Result r = new Result();
        BufferedReader in = new BufferedReader(source);
        String header = in.readLine();
        if (header == null) {
            r.error = "The file is empty.";
            return r;
        }
        if (header.startsWith("﻿")) header = header.substring(1);
        char sep = header.indexOf(';') >= 0 && header.indexOf(',') < 0 ? ';' : ',';
        List<String> names = split(header, sep);
        for (int i = 0; i < names.size(); i++) {
            String n = names.get(i);
            if (r.timeColumn < 0 && isTimeHeader(n)) {
                r.timeColumn = i;
                continue;
            }
            EnvMetric m = metricFor(n);
            if (m != null && !r.columns.containsValue(m)) {
                r.columns.put(i, m);
                r.headers.put(i, n);
                if ((m == EnvMetric.AIR_TEMP || m == EnvMetric.WATER_TEMP) && isFahrenheit(n)) r.fahrenheit.add(i);
            }
        }
        if (r.timeColumn < 0) {
            r.error = "No date or time column was found. The first row must name the columns, one of them \"Time\" or \"Date\".";
            return r;
        }
        if (r.columns.isEmpty()) {
            r.error = "No column could be matched to a measure. Use names such as Temperature, Humidity, CO2, PPFD, pH or EC.";
            return r;
        }
        List<String> lines = new ArrayList<>();
        List<String> times = new ArrayList<>();
        for (String l; (l = in.readLine()) != null; ) {
            lines.add(l);
            List<String> cells = split(l, sep);
            if (r.timeColumn < cells.size()) times.add(cells.get(r.timeColumn));
        }
        if (order == DateOrder.AUTO && hasSlashedDates(times)) {
            order = detectOrder(times);
            if (order == null) {
                r.error = "The dates mix day/month and month/day (some have a first number above 12, others a second). "
                        + "Export the file again with one date format.";
                return r;
            }
            if (order == DateOrder.AUTO) {
                r.needsOrder = true;
                r.error = "Dates such as " + firstSlashed(times) + " could be day/month/year or month/day/year, "
                        + "and no day in the file is above 12 to tell. Choose how to read them.";
                return r;
            }
        }
        r.order = order;
        int lineNo = 1;
        for (String line : lines) {
            lineNo++;
            if (line.trim().isEmpty()) continue;
            r.rows++;
            List<String> cells = split(line, sep);
            long[] t = r.timeColumn < cells.size() ? parseTime(cells.get(r.timeColumn), order) : null;
            if (t == null) {
                r.skippedRows++;
                note(r, "line " + lineNo + ": the time is not a date such as 2026-12-20 14:30");
                continue;
            }
            if (t[0] > today) {
                r.skippedRows++;
                note(r, "line " + lineNo + ": the date is in the future");
                continue;
            }
            for (Map.Entry<Integer, EnvMetric> c : r.columns.entrySet()) {
                if (c.getKey() >= cells.size() || cells.get(c.getKey()).isEmpty()) continue;
                double v;
                try {
                    v = Double.parseDouble(cells.get(c.getKey()).replace(',', '.'));
                } catch (NumberFormatException e) {
                    r.skippedValues++;
                    note(r, "line " + lineNo + ": \"" + cells.get(c.getKey()) + "\" is not a number");
                    continue;
                }
                EnvMetric m = c.getValue();
                if (r.fahrenheit.contains(c.getKey())) v = Math.round((v - 32) * 5 / 9 * 100) / 100.0;
                if (v < m.min || v > m.max) {
                    r.skippedValues++;
                    note(r, "line " + lineNo + ": " + m.label().toLowerCase(Locale.ROOT) + " " + v + " is outside "
                            + m.min + "–" + m.max + " " + m.unit());
                    continue;
                }
                if (r.readings.size() >= MAX_READINGS) {
                    r.error = "The file has more than " + MAX_READINGS + " values. Split it, or export hourly averages.";
                    return r;
                }
                EnvReading e = new EnvReading(locationId, t[0], (int) t[1], m, v);
                e.source = SOURCE;
                r.readings.add(e);
                r.firstDay = Math.min(r.firstDay, t[0]);
                r.lastDay = Math.max(r.lastDay, t[0]);
            }
        }
        if (r.readings.isEmpty() && r.error == null) r.error = "No usable values were found in the file.";
        return r;
    }

    private static String firstSlashed(List<String> cells) {
        for (String c : cells) if (SLASHED.matcher(c.trim()).matches()) return c.trim();
        return "";
    }

    private static void note(Result r, String p) {
        if (r.problems.size() < 5) r.problems.add(p);
    }
}
