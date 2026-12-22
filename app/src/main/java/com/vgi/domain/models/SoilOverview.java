package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** Everything the Soil & Fertilizer screen shows for one location. */
public class SoilOverview {
    /** Crop on the location with its pH range, for comparing tests. */
    public static class Crop {
        public long batchId;
        public String name;
        public double phMin, phMax;
    }

    public List<Location> locations = new ArrayList<>();
    /** The selected location, or null when the farm has none. */
    public Location location;
    /** Newest first. */
    public List<SoilTest> tests = new ArrayList<>();
    /** Planned first (soonest first), then applied (newest first). */
    public List<FertilizerApplication> applications = new ArrayList<>();
    public List<Fertilizer> products = new ArrayList<>();
    /** Growing batches at the location. */
    public List<Crop> crops = new ArrayList<>();
}
