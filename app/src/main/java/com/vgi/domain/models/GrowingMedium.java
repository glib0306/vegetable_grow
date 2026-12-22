package com.vgi.domain.models;

/**
 * What the crop grows in (FR-019 substrate classification). Water retention and drainage are the
 * typical behaviour of each medium, for orientation only; a mix can behave differently.
 */
public enum GrowingMedium {
    SOIL("Soil (in ground)", null, null),
    POTTING_MIX("Potting or raised-bed mix", "Medium", "Good"),
    PEAT_MIX("Peat-based mix", "High", "Moderate"),
    COCO_COIR("Coco coir", "High", "Good"),
    ROCKWOOL("Rockwool", "High", "Good"),
    PERLITE("Perlite", "Low", "Very good"),
    VERMICULITE("Vermiculite", "High", "Moderate"),
    CLAY_PEBBLES("Expanded clay pebbles", "Low", "Very good"),
    NUTRIENT_SOLUTION("Nutrient solution (hydroponic or aeroponic)", null, null);

    private final String label;
    /** Typical water retention and drainage; null where it depends on the sample (soil) or does not apply. */
    public final String retention, drainage;

    GrowingMedium(String label, String retention, String drainage) {
        this.label = label;
        this.retention = retention;
        this.drainage = drainage;
    }

    public String label() { return label; }

    public boolean isSoil() { return this == SOIL; }

    public boolean isSolution() { return this == NUTRIENT_SOLUTION; }

    public static GrowingMedium fromCode(String code) {
        for (GrowingMedium m : values()) if (m.name().equals(code)) return m;
        return SOIL;
    }
}
