package com.vgi.domain.models;

/** The ten cultivation environments of SRS 9.2. Codes are stored in SQLite; never rename them. */
public enum EnvironmentType {
    OUTDOOR_FARM("Outdoor Farm", false, false),
    GREENHOUSE("Greenhouse", true, false),
    APARTMENT_BALCONY("Apartment and Balcony", false, true),
    ROOFTOP_GARDEN("Rooftop Garden", false, true),
    INDOOR_GARDEN("Indoor Garden", true, true),
    VERTICAL_FARM("Vertical Farm", true, false),
    HYDROPONICS("Hydroponics", true, false),
    AEROPONICS("Aeroponics", true, false),
    CONTAINER_GARDEN("Container Garden", false, true),
    RESEARCH_FACILITY("Research Facility", true, false);

    private final String displayName;
    private final boolean controlledClimate;
    private final boolean containerBased;

    EnvironmentType(String displayName, boolean controlledClimate, boolean containerBased) {
        this.displayName = displayName;
        this.controlledClimate = controlledClimate;
        this.containerBased = containerBased;
    }

    public String getDisplayName() { return displayName; }
    public boolean isControlledClimate() { return controlledClimate; }
    public boolean isContainerBased() { return containerBased; }
    public boolean isSoilless() { return this == HYDROPONICS || this == AEROPONICS; }

    /**
     * Typical reference evapotranspiration (mm/day) used as a default when nothing is measured:
     * open sites in the growing season, protected cultivation, and indoor rooms.
     */
    public double referenceEt0() {
        switch (this) {
            case GREENHOUSE: case RESEARCH_FACILITY: return 3.5;
            case INDOOR_GARDEN: case VERTICAL_FARM: case HYDROPONICS: case AEROPONICS: return 2.5;
            default: return 5.0;
        }
    }

    /** Share of floor area normally kept for paths. */
    public double defaultAccessFraction() {
        return containerBased || isSoilless() || this == VERTICAL_FARM ? 0.0 : 0.15;
    }

    public static EnvironmentType fromCode(String code) {
        for (EnvironmentType t : values()) {
            if (t.name().equals(code)) return t;
        }
        return OUTDOOR_FARM;
    }
}
