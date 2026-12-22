package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** FR-006 to FR-011 one location's profile, growing units and crop history. */
public class SiteOverview {

    /** A batch grown here, newest first. */
    public static class Planting {
        public long batchId;
        public String crop;
        public String family;
        public long plantingDay;
        public int plants;
        public boolean active;
        /** The growing unit it was planted in, or null. */
        public String unit;
    }

    public Location location;
    public SiteProfile profile;
    public final List<GrowingUnit> units = new ArrayList<>();
    public final List<Planting> history = new ArrayList<>();
    public final List<VegetableSpecies> species = new ArrayList<>();
    /** FR-006 boundary corners as {latitude, longitude}, in order. */
    public final List<double[]> boundary = new ArrayList<>();
}
