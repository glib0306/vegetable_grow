package com.vgi.core.utilities;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Locale;
import java.util.TimeZone;

/** Number, unit and date helpers shared by all features. Storage is always metric. */
public final class Formats {
    public static final double SQFT_PER_M2 = 10.7639104;
    private static final String PREFS = "vgi_ui";

    private Formats() { }

    public static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean imperial(Context c) {
        return "IMPERIAL".equals(prefs(c).getString("units", "METRIC"));
    }

    public static String area(Context c, double m2) {
        if (imperial(c)) return String.format(Locale.getDefault(), "%,.0f ft²", m2 * SQFT_PER_M2);
        return m2 >= 10000
                ? String.format(Locale.getDefault(), "%,.2f ha", m2 / 10000.0)
                : String.format(Locale.getDefault(), "%,.1f m²", m2);
    }

    /** FR-036: the chosen currency code (ISO 4217), or "" for plain numbers. */
    public static String currency(Context c) {
        return prefs(c).getString("currency", "");
    }

    /** Money with the chosen currency's symbol and usual decimals; a plain 2-decimal number when none is chosen. */
    public static String money(Context c, double v) {
        String code = currency(c);
        if (code.isEmpty()) return number(v, 2);
        return money(code, v, Locale.getDefault());
    }

    static String money(String code, double v, Locale locale) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "–";
        java.util.Currency cur;
        try {
            cur = java.util.Currency.getInstance(code);
        } catch (IllegalArgumentException e) {
            return number(v, 2);
        }
        int digits = Math.max(0, cur.getDefaultFractionDigits());
        String amount = String.format(locale, "%,." + digits + "f", Math.abs(v));
        String sign = v < 0 && Math.abs(v) >= 0.5 * Math.pow(10, -digits) ? "-" : "";
        String symbol = cur.getSymbol(locale);
        return symbol.equals(code) ? sign + amount + " " + code : sign + symbol + amount;
    }

    public static String number(double v, int decimals) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "–";
        return String.format(Locale.getDefault(), "%,." + decimals + "f", v);
    }

    /** Up to {@code max} decimals without padding zeros; "–" for NaN. */
    public static String compact(double v, int max) {
        if (Double.isNaN(v)) return "–";
        double f = Math.pow(10, max), r = Math.round(v * f) / f;
        int dec = 0;
        while (dec < max && Math.abs(r * Math.pow(10, dec) - Math.rint(r * Math.pow(10, dec))) > 1e-9) dec++;
        return number(r, dec);
    }

    /** A wait in words, rounded up: "45 s", "3 min". */
    public static String duration(long ms) {
        long s = (ms + 999) / 1000;
        return s < 60 ? s + " s" : ((s + 59) / 60) + " min";
    }

    /** Today's date as days since 1970-01-01 in the device's time zone. */
    public static long todayEpochDay() {
        return dayOf(System.currentTimeMillis());
    }

    /** The local calendar day (days since 1970-01-01) of a moment in time. */
    public static long dayOf(long millis) {
        return Math.floorDiv(millis + TimeZone.getDefault().getOffset(millis), 86_400_000L);
    }

    /** Formats an epoch day as a short local date, e.g. "Jan 2, 2027". */
    public static String date(long epochDay) {
        java.text.DateFormat f = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new java.util.Date(epochDay * 86_400_000L));
    }

    /** Parses a decimal from user input, accepting a comma as decimal separator. NaN if blank or invalid. */
    public static double parse(CharSequence text) {
        if (text == null) return Double.NaN;
        String s = text.toString().trim().replace(',', '.');
        if (s.isEmpty()) return Double.NaN;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }
}
