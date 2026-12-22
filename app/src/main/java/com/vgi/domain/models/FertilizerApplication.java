package com.vgi.domain.models;

/** A fertilizer application at a location, either done or planned (FR-020 schedules and history). */
public class FertilizerApplication {
    public enum Method {
        BROADCAST("Broadcast"), BAND("Band or side-dress"), TOP_DRESS("Top-dress (containers)"),
        FERTIGATION("Fertigation"), FOLIAR("Foliar spray"), SOLUTION("Added to nutrient solution");

        private final String label;
        Method(String label) { this.label = label; }
        public String label() { return label; }

        public static Method fromCode(String code) {
            for (Method m : values()) if (m.name().equals(code)) return m;
            return null;
        }
    }

    public long id;
    public long fertilizerId;
    public String fertilizerName;
    public double nPct, p2o5Pct, k2oPct;
    public long locationId;
    public String locationName;
    /** Optional crop batch the application was for; null when it was for the whole location. */
    public Long batchId;
    public String cropName;
    /** True when it is a planned (scheduled) application that has not been done yet. */
    public boolean planned;
    public long day;
    public double quantityKg;
    public Method method;
    public String notes;
}
