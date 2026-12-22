package com.vgi.domain.models;

/**
 * The 12 USDA soil texture classes (FR-019). Water retention and drainage are the usual tendency
 * of each class; structure, organic matter and compaction change them in a real field.
 */
public enum SoilTexture {
    SAND("Sand", "Low", "Very fast"),
    LOAMY_SAND("Loamy sand", "Low", "Fast"),
    SANDY_LOAM("Sandy loam", "Low to medium", "Good"),
    LOAM("Loam", "Medium", "Good"),
    SILT_LOAM("Silt loam", "High", "Moderate"),
    SILT("Silt", "High", "Moderate"),
    SANDY_CLAY_LOAM("Sandy clay loam", "Medium", "Moderate"),
    CLAY_LOAM("Clay loam", "High", "Moderate to slow"),
    SILTY_CLAY_LOAM("Silty clay loam", "High", "Slow"),
    SANDY_CLAY("Sandy clay", "Medium", "Slow"),
    SILTY_CLAY("Silty clay", "High", "Slow"),
    CLAY("Clay", "High", "Slow");

    private final String label;
    public final String retention, drainage;

    SoilTexture(String label, String retention, String drainage) {
        this.label = label;
        this.retention = retention;
        this.drainage = drainage;
    }

    public String label() { return label; }

    public static SoilTexture fromCode(String code) {
        if (code == null) return null;
        for (SoilTexture t : values()) if (t.name().equals(code)) return t;
        return null;
    }
}
