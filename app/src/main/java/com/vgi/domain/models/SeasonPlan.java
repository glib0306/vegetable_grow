package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** FR-015 the season planner's data for one location: its monthly climate and the planned sowings. */
public class SeasonPlan {

    public static class Planned {
        public long id;
        public long locationId;
        public long speciesId;
        public String crop;
        public long sowDay;
        public int plants;
        public String note;
        /** The batch made from this plan, or 0 while it is only planned. */
        public long batchId;
    }

    public final List<Location> locations = new ArrayList<>();
    public Location location;
    /** 12 monthly means, January first; null when not entered. */
    public double[] monthly;
    public final List<VegetableSpecies> species = new ArrayList<>();
    public final List<Planned> plans = new ArrayList<>();
}
