package com.vgi.domain.models;

/** One value measured at a location at a given time (FR-024), typed in by hand or, later, from a sensor (FR-025). */
public class EnvReading {
    public static final String SOURCE_MANUAL = "MANUAL";

    public long id;
    public long locationId;
    public String locationName;
    public long day;
    /** Minutes after midnight, 0–1439. */
    public int minute;
    public EnvMetric metric;
    public double value;
    public String source = SOURCE_MANUAL;
    /** The growing unit (bed, container, rack) it was for; 0 for the whole location. */
    public long unitId;
    public String unitName;
    public String notes;
    /** Readings saved together share this time stamp, which groups them into one log entry. */
    public long createdAt;

    /** Sort and chart key: minutes since the epoch. */
    public long time() { return day * 1440 + minute; }

    public EnvReading() { }

    public EnvReading(long locationId, long day, int minute, EnvMetric metric, double value) {
        this.locationId = locationId;
        this.day = day;
        this.minute = minute;
        this.metric = metric;
        this.value = value;
    }
}
