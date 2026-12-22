package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** Everything the Environment screen shows for one location. */
public class EnvOverview {
    /** The needs of a crop growing at the location. */
    public static class Crop {
        public String name;
        public double tempMin, tempOptLow, tempOptHigh, tempMax;
        public double dliMin, phMin, phMax;
    }

    public List<Location> locations = new ArrayList<>();
    public Location location;
    public List<Crop> crops = new ArrayList<>();
    /** Newest first. */
    public List<EnvReading> readings = new ArrayList<>();
}
