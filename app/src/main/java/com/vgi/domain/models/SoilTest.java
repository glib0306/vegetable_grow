package com.vgi.domain.models;

/** One soil or growing-medium test at a location (FR-019). NaN means "not measured". */
public class SoilTest {
    public long id;
    public long locationId;
    public String locationName;
    public long day;
    public GrowingMedium medium = GrowingMedium.SOIL;
    /** Null when not known. */
    public SoilTexture texture;
    public double sandPct = Double.NaN, siltPct = Double.NaN, clayPct = Double.NaN;
    public double ph = Double.NaN;
    /** Electrical conductivity in dS/m (the same number as mS/cm). */
    public double ec = Double.NaN;
    public double moisturePct = Double.NaN;
    public double organicMatterPct = Double.NaN;
    public double nPpm = Double.NaN, pPpm = Double.NaN, kPpm = Double.NaN;
    /** GOOD, MODERATE or POOR as observed by the grower; null when not recorded. */
    public String drainage;
    public String notes;

    public boolean hasParticleSizes() {
        return !Double.isNaN(sandPct) && !Double.isNaN(siltPct) && !Double.isNaN(clayPct);
    }

    public boolean hasNutrients() {
        return !Double.isNaN(nPpm) || !Double.isNaN(pPpm) || !Double.isNaN(kPpm);
    }

    public static String drainageLabel(String code) {
        if ("GOOD".equals(code)) return "Drains well";
        if ("MODERATE".equals(code)) return "Drains slowly";
        if ("POOR".equals(code)) return "Waterlogs";
        return null;
    }
}
