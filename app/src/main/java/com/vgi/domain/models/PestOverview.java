package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** Everything the Pests & Diseases screen shows for one location. */
public class PestOverview {
    public static class Crop {
        public long batchId;
        public String name;
        public String family;

        @Override public String toString() { return name; }
    }

    public List<Location> locations = new ArrayList<>();
    public Location location;
    /** Active crops at the location, newest planting first. */
    public List<Crop> crops = new ArrayList<>();
    /** Scouting and treatments at the location, newest first. */
    public List<PestRecord> records = new ArrayList<>();
    /** Saved symptom checks, newest first (whole farm). */
    public List<Diagnosis> diagnoses = new ArrayList<>();
}
