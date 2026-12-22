package com.vgi.domain.models;

/** A quantity that can be monitored at a location (FR-024), with the unit it is stored in and its plausible range. */
public enum EnvMetric {
    AIR_TEMP("Air temp", "Air temperature", "°C", -40, 60, 1),
    HUMIDITY("Humidity", "Relative humidity", "%", 0, 100, 0),
    PPFD("PPFD", "Light (PPFD)", "µmol/m²/s", 0, 2500, 0),
    DLI("DLI", "Daily light integral", "mol/m²/day", 0, 70, 1),
    CO2("CO₂", "CO₂", "ppm", 100, 10000, 0),
    SOIL_MOISTURE("Soil moisture", "Soil moisture", "%", 0, 100, 0),
    WATER_TEMP("Water temp", "Water temperature", "°C", 0, 45, 1),
    PH("pH", "pH", "", 0, 14, 1),
    EC("EC", "EC", "mS/cm", 0, 20, 2),
    AIR_SPEED("Air speed", "Air movement", "m/s", 0, 20, 1),
    WATER_LEVEL("Water level", "Water level", "cm", 0, 1000, 0);

    private final String shortLabel, label, unit;
    public final double min, max;
    /** Decimals used when showing a value. */
    public final int decimals;

    EnvMetric(String shortLabel, String label, String unit, double min, double max, int decimals) {
        this.shortLabel = shortLabel;
        this.label = label;
        this.unit = unit;
        this.min = min;
        this.max = max;
        this.decimals = decimals;
    }

    public String label() { return label; }

    public String unit() { return unit; }

    /** Short name for narrow form fields; the unit goes in the field's suffix. */
    public String shortLabel() { return shortLabel; }

    /** Label with the unit in brackets, for form fields and table headers. */
    public String labelWithUnit() { return unit.isEmpty() ? label : label + " (" + unit + ")"; }

    public static EnvMetric fromCode(String code) {
        try {
            return valueOf(code);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
