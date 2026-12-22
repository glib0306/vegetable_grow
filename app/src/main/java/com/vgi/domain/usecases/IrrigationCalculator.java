package com.vgi.domain.usecases;

/** Crop water requirement (FR-021) following FAO-56: ETc = Kc x ET0. */
public final class IrrigationCalculator {

    private IrrigationCalculator() { }

    /** Daily crop evapotranspiration in mm. */
    public static double cropEvapotranspirationMm(double et0MmPerDay, double kc) {
        if (et0MmPerDay < 0 || kc < 0) throw new IllegalArgumentException("ET0 and Kc must be >= 0");
        return et0MmPerDay * kc;
    }

    /** Net irrigation need after effective rainfall, never negative. */
    public static double netIrrigationMm(double etcMm, double effectiveRainMm) {
        return Math.max(0, etcMm - Math.max(0, effectiveRainMm));
    }

    /**
     * Gross water volume in litres for an area. 1 mm over 1 m2 is exactly 1 litre.
     * @param efficiency application efficiency, e.g. 0.9 drip, 0.75 sprinkler, 0.6 manual.
     */
    public static double grossLitres(double netMm, double areaM2, double efficiency) {
        if (efficiency <= 0 || efficiency > 1) throw new IllegalArgumentException("efficiency must be in (0, 1]");
        SpacingCalculator.requirePositive(areaM2, "areaM2");
        return Math.max(0, netMm) * areaM2 / efficiency;
    }

    public static double efficiencyFor(String method) {
        if (method == null) return 0.6;
        switch (method) {
            case "DRIP": return 0.90;
            case "SPRINKLER": return 0.75;
            case "HYDROPONIC": return 0.95;
            default: return 0.60;
        }
    }
}
