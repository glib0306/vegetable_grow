package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/**
 * Research trials (SRS 4.6 researcher, FR-032 research reports): an experiment compares treatments,
 * each grown as one or more plots. A plot is an ordinary planting batch, so its harvests and
 * observations are the farm's real records.
 */
public class Experiment {

    public enum Factor {
        CULTIVAR("Cultivars or crops"), FERTILIZER("Fertilizer or feeding"), IRRIGATION("Irrigation"),
        MEDIUM("Growing medium"), SPACING("Spacing or density"), ENVIRONMENT("Environment"), OTHER("Other");

        public final String label;

        Factor(String label) { this.label = label; }

        public static Factor fromCode(String c) {
            for (Factor f : values()) if (f.name().equals(c)) return f;
            return OTHER;
        }
    }

    /** One plot's results, read from its batch. NaN means not recorded. */
    public static class Plot {
        public long id;
        public long batchId;
        public String crop;
        public String location;
        public long plantingDay;
        public int plants;
        /** Marketable kg: picked minus rejected. */
        public double harvestKg;
        public double rejectedKg;
        public int harvests;
        public long firstHarvestDay = -1;
        public double heightCm = Double.NaN;
        public double leaves = Double.NaN;
        public double health = Double.NaN;
        public long lastObservationDay = -1;

        public double kgPerPlant() { return plants > 0 && harvests > 0 ? harvestKg / plants : Double.NaN; }

        public double daysToFirstHarvest() { return firstHarvestDay < 0 ? Double.NaN : firstHarvestDay - plantingDay; }

        public double rejectedShare() {
            double total = harvestKg + rejectedKg;
            return total > 0 ? rejectedKg / total : Double.NaN;
        }
    }

    public static class Treatment {
        public long id;
        public String name;
        public String description;
        public boolean control;
        public final List<Plot> plots = new ArrayList<>();
    }

    public long id;
    public String title;
    public String hypothesis;
    public Factor factor = Factor.OTHER;
    public long startDay;
    public boolean closed;
    public String conclusion;
    public int plotCount;
    public final List<Treatment> treatments = new ArrayList<>();
}
