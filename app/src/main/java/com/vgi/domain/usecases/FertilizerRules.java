package com.vgi.domain.usecases;

import java.util.Locale;

/**
 * Fertilizer rules and nutrient arithmetic (FR-020). Product grades are N, P2O5 and K2O in % by
 * weight, as printed on fertilizer labels.
 */
public final class FertilizerRules {
    private static final double EPS = 1e-6;
    /** Mass fraction of P in P2O5 and of K in K2O. */
    public static final double P_PER_P2O5 = 0.4364, K_PER_K2O = 0.8301;

    private FertilizerRules() { }

    public static String product(String name, double n, double p2o5, double k2o, double stockKg) {
        if (name == null || name.trim().isEmpty()) return "Enter a product name.";
        if (bad(n) || bad(p2o5) || bad(k2o)) return "Nutrient percentages must be between 0 and 100.";
        if (n + p2o5 + k2o > 100 + EPS) return "N, P2O5 and K2O together cannot be more than 100 %.";
        if (!Double.isNaN(stockKg) && stockKg < 0) return "Stock cannot be negative.";
        return null;
    }

    private static boolean bad(double v) { return Double.isNaN(v) || v < 0 || v > 100; }

    /**
     * @param stockKg stock of the product, NaN when stock is not tracked. Only checked for an
     *                application that is done now; a plan takes stock when it is marked done.
     */
    public static String application(double quantityKg, long day, long today, boolean planned, double stockKg) {
        if (Double.isNaN(quantityKg) || quantityKg <= 0) return "Enter the amount in kg.";
        if (planned && day < today) return "A planned application needs today or a later date.";
        if (!planned && day > today) return "A date in the future can only be planned. Choose Plan instead.";
        if (!planned && !Double.isNaN(stockKg) && quantityKg > stockKg + EPS) {
            return String.format(Locale.US, "Only %s kg of this product is in stock. Add stock or lower the amount.",
                    kg(Math.max(0, stockKg)));
        }
        return null;
    }

    public static String addStock(double kg, double cost) {
        if (Double.isNaN(kg) || kg <= 0) return "Enter the amount added in kg.";
        if (!Double.isNaN(cost) && cost < 0) return "Cost cannot be negative.";
        return null;
    }

    /** Grams of nutrient in a quantity of product. */
    public static double nutrientGrams(double productKg, double pct) {
        return productKg * 10 * pct; // kg × 1000 g/kg × pct / 100
    }

    /**
     * Product needed to supply a target nutrient rate over an area.
     * @return kg of product, or NaN when the product does not contain the nutrient.
     */
    public static double productKgFor(double targetGramsPerM2, double areaM2, double pct) {
        if (!(pct > 0) || Double.isNaN(targetGramsPerM2) || Double.isNaN(areaM2)) return Double.NaN;
        return targetGramsPerM2 * areaM2 / (pct * 10);
    }

    static String kg(double v) {
        double r = Math.round(v * 100) / 100.0;
        return r == Math.rint(r) ? String.valueOf((long) r) : String.valueOf(r);
    }
}
