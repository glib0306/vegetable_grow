package com.vgi.domain.models;

/** Water applied at a location on one day (FR-021). */
public class IrrigationRecord {
    public long id;
    public long locationId;
    public String locationName;
    public long day;
    public IrrigationMethod method = IrrigationMethod.MANUAL;
    public double litres;
    /** Minutes the system ran, NaN when not recorded. */
    public double durationMin = Double.NaN;
    /** Soil or medium moisture before watering in %, NaN when not measured. */
    public double moisturePct = Double.NaN;
    /** The growing unit (bed, container, rack) it was for; 0 for the whole location. */
    public long unitId;
    public String unitName;
    public String notes;
}
