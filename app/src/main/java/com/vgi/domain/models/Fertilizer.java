package com.vgi.domain.models;

/** A fertilizer product in the farm's inventory (FR-020). Grade is N, P2O5 and K2O in % by weight. */
public class Fertilizer {
    public long id;
    public String name;
    public boolean organic;
    public double nPct, p2o5Pct, k2oPct;
    /** Free text such as "Fe 0.1 %, Zn 0.05 %"; null when none. */
    public String micronutrients;
    /** Stock on hand in kg, or NaN when the grower does not track stock for this product. */
    public double stockKg = Double.NaN;
    public String notes;

    public boolean tracksStock() { return !Double.isNaN(stockKg); }

    /** "10-10-10" style label, decimals only when needed. */
    public String grade() {
        return pct(nPct) + "-" + pct(p2o5Pct) + "-" + pct(k2oPct);
    }

    private static String pct(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 10) / 10.0);
    }
}
