package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** Everything the Water & Irrigation screen shows for one location. */
public class WaterOverview {
    /** An active planting with what the water estimate needs. */
    public static class Crop {
        public long batchId;
        public String name;
        public int plants;
        public long plantingDay, harvestDay;
        public double kcMid;
        /** Plant spacing in cm (in the row and between rows). */
        public double inRowCm, rowCm;
    }

    public List<Location> locations = new ArrayList<>();
    public Location location;
    public List<Crop> crops = new ArrayList<>();
    /** Newest first. */
    public List<IrrigationRecord> records = new ArrayList<>();
    public List<IrrigationSchedule> schedules = new ArrayList<>();
    /** Reference evapotranspiration set by the user in mm/day, NaN when not set. */
    public double et0 = Double.NaN;
}
