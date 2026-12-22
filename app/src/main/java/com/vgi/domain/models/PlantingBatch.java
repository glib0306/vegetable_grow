package com.vgi.domain.models;

public class PlantingBatch {
    public long id;
    public long locationId;
    /** FR-007/FR-011 the growing unit (zone, bed, rack…) inside the location, or null. */
    public Long unitId;
    public long speciesId;
    public String speciesName;
    public String locationName;
    public int plantCount;
    /** Epoch day (days since 1970-01-01). */
    public long plantingEpochDay;
    public long expectedHarvestEpochDay;
    public String stage;
    /** ACTIVE while growing; HARVESTED after the final harvest; CLOSED if ended without one. */
    public String status;
    /** Marketable kilograms harvested so far (picked minus rejected). */
    public double harvestedKg;
    public double soldKg;

    public boolean isActive() { return status == null || "ACTIVE".equals(status); }

    /** Kilograms harvested but not yet sold. */
    public double availableKg() { return Math.max(0, harvestedKg - soldKg); }
}
