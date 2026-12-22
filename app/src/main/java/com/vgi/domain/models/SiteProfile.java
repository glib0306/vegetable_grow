package com.vgi.domain.models;

/**
 * FR-006 to FR-011 what is known about a location's growing conditions and equipment. Every field is
 * optional: NaN or null means not recorded.
 */
public class SiteProfile {

    public enum Exposure {
        FULL_SUN("Full sun (6 h or more)"), PART_SUN("Part sun (3–6 h)"), SHADE("Shade (under 3 h)");
        public final String label;
        Exposure(String label) { this.label = label; }
    }

    public enum Wind {
        SHELTERED("Sheltered"), MODERATE("Some wind"), EXPOSED("Exposed, windy");
        public final String label;
        Wind(String label) { this.label = label; }
    }

    public enum Drainage {
        GOOD("Drains well"), MODERATE("Drains slowly"), POOR("Puddles, waterlogs");
        public final String label;
        Drainage(String label) { this.label = label; }
    }

    public long locationId;
    /** Hours of direct sun on a clear day in the growing season. */
    public double sunHours = Double.NaN;
    public Exposure exposure;
    public Wind wind;
    public Drainage drainage;
    public double waterStorageL = Double.NaN;
    /** Total grow-light power and hours on per day. */
    public double lightWatts = Double.NaN;
    public double lightHours = Double.NaN;
    /** Price of one kWh, in the user's own currency. */
    public double kwhPrice = Double.NaN;
    /** Rooftop: the load limit a structural engineer gave, kg/m². VGI never estimates it. */
    public double maxLoadKgM2 = Double.NaN;
    public String notes;
}
