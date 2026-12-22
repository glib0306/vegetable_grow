package com.vgi.domain.usecases;

/**
 * Space Optimization Engine (SRS 6.2).
 * Square (rectangular) and triangular (offset/hex) layouts, with an access-path allowance.
 */
public final class SpacingCalculator {

    public enum Layout { RECTANGULAR, TRIANGULAR }

    private SpacingCalculator() { }

    /** Plants per square metre for the given spacing (cm). */
    public static double plantsPerSquareMetre(double inRowCm, double rowCm, Layout layout) {
        requirePositive(inRowCm, "inRowCm");
        requirePositive(rowCm, "rowCm");
        double inRowM = inRowCm / 100.0;
        double rowM = rowCm / 100.0;
        if (layout == Layout.TRIANGULAR) {
            // Equilateral offset grid: rows are sqrt(3)/2 * s apart for the same in-row spacing s.
            // We keep the user's row spacing if it is wider than that.
            double minRow = inRowM * Math.sqrt(3) / 2.0;
            rowM = Math.max(rowM * Math.sqrt(3) / 2.0, minRow);
        }
        return 1.0 / (inRowM * rowM);
    }

    /**
     * Maximum plant quantity in a bed of length x width (m), placing whole plants on a grid that
     * keeps half a spacing from each edge.
     */
    public static int maxPlantsInBed(double lengthM, double widthM, double inRowCm, double rowCm) {
        requirePositive(lengthM, "lengthM");
        requirePositive(widthM, "widthM");
        requirePositive(inRowCm, "inRowCm");
        requirePositive(rowCm, "rowCm");
        int perRow = (int) Math.floor(lengthM * 100.0 / inRowCm + 1e-9);
        int rows = (int) Math.floor(widthM * 100.0 / rowCm + 1e-9);
        return Math.max(0, perRow) * Math.max(0, rows);
    }

    /** Plants for an area after reserving a fraction (0..0.9) for maintenance access paths. */
    public static int plantsForArea(double areaM2, double accessFraction, double inRowCm, double rowCm,
                                    Layout layout) {
        requirePositive(areaM2, "areaM2");
        if (accessFraction < 0 || accessFraction > 0.9) {
            throw new IllegalArgumentException("accessFraction must be between 0 and 0.9");
        }
        double usable = areaM2 * (1.0 - accessFraction);
        return (int) Math.floor(usable * plantsPerSquareMetre(inRowCm, rowCm, layout) + 1e-9);
    }

    /** Fraction (0..1) of area occupied by plant footprints. */
    public static double utilization(int plants, double inRowCm, double rowCm, double areaM2) {
        requirePositive(areaM2, "areaM2");
        double footprint = plants * (inRowCm / 100.0) * (rowCm / 100.0);
        return Math.min(1.0, footprint / areaM2);
    }

    /** Seed quantity for a planting, allowing for germination rate and a safety margin. */
    public static int seedsRequired(int plants, double germinationRate, double safetyMargin) {
        if (germinationRate <= 0 || germinationRate > 1) {
            throw new IllegalArgumentException("germinationRate must be in (0, 1]");
        }
        return (int) Math.ceil(plants / germinationRate * (1.0 + Math.max(0, safetyMargin)) - 1e-9);
    }

    static void requirePositive(double v, String name) {
        if (!(v > 0) || Double.isInfinite(v)) {
            throw new IllegalArgumentException(name + " must be a positive number");
        }
    }
}
