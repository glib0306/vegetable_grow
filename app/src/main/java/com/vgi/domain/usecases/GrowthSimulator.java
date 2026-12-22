package com.vgi.domain.usecases;

import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.List;

/**
 * Crop Growth Simulation (FR-018), first version.
 * Uses growing degree days (GDD): the species' average days to maturity are converted to a thermal
 * requirement at its optimum temperature, then the simulation accumulates GDD at the site's
 * temperature. Above the optimum, development does not speed up further.
 */
public final class GrowthSimulator {

    public static final class StageEstimate {
        public final String stage;
        public final int startDay;
        StageEstimate(String stage, int startDay) {
            this.stage = stage;
            this.startDay = startDay;
        }
    }

    public static final class Result {
        public int daysToHarvest;           // -1 if the crop cannot mature
        public double requiredGdd;
        public double gddPerDay;
        public final List<StageEstimate> stages = new ArrayList<>();
        public final List<String> limitations = new ArrayList<>();
        public double yieldKgMin;
        public double yieldKgMax;
        public double waterLitres;
    }

    /** Fraction of time to harvest at which each stage begins (generic fruiting vegetable). */
    private static final String[] STAGES = {"Germination", "Seedling", "Vegetative", "Flowering", "Fruiting / bulking", "Maturity"};
    private static final double[] STAGE_START = {0.0, 0.08, 0.20, 0.50, 0.65, 0.90};

    private GrowthSimulator() { }

    /** The stage at a share of the thermal time to harvest (0 at sowing, 1 at harvest). */
    public static String stageAt(double fraction) {
        String stage = STAGES[0];
        for (int i = 0; i < STAGES.length; i++) if (fraction >= STAGE_START[i]) stage = STAGES[i];
        return stage;
    }

    /** Thermal time (degree days) the species needs from sowing to harvest. */
    public static double requiredGdd(VegetableSpecies s) {
        double optimum = (s.tempOptLowC + s.tempOptHighC) / 2.0;
        return s.averageDaysToMaturity() * Math.max(0.1, optimum - s.baseTempC);
    }

    public static double dailyGdd(VegetableSpecies s, double avgTempC) {
        double effective = Math.min(avgTempC, s.tempOptHighC);
        return Math.max(0, effective - s.baseTempC);
    }

    /**
     * @param avgTempC     expected mean daily temperature for the season
     * @param areaM2       planted area
     * @param et0MmPerDay  reference evapotranspiration (use about 2–3 indoors, 4–6 outdoors in summer)
     */
    public static Result simulate(VegetableSpecies s, double avgTempC, double areaM2, double et0MmPerDay) {
        Result r = new Result();
        double optimum = (s.tempOptLowC + s.tempOptHighC) / 2.0;
        r.requiredGdd = s.averageDaysToMaturity() * Math.max(0.1, optimum - s.baseTempC);
        r.gddPerDay = dailyGdd(s, avgTempC);

        if (avgTempC < s.tempMinC || r.gddPerDay <= 0) {
            r.daysToHarvest = -1;
            r.limitations.add("Temperature is too low for development.");
            return r;
        }
        r.daysToHarvest = (int) Math.ceil(r.requiredGdd / r.gddPerDay);
        if (avgTempC > s.tempMaxC) r.limitations.add("Heat stress will reduce yield and quality.");
        if (r.daysToHarvest > s.daysToMaturityMax * 1.5) r.limitations.add("Cool conditions greatly extend the crop cycle.");

        for (int i = 0; i < STAGES.length; i++) {
            r.stages.add(new StageEstimate(STAGES[i], (int) Math.round(STAGE_START[i] * r.daysToHarvest)));
        }

        double yieldFactor = 1.0;
        if (avgTempC < s.tempOptLowC || avgTempC > s.tempOptHighC) yieldFactor = 0.75;
        if (avgTempC > s.tempMaxC) yieldFactor = 0.4;
        r.yieldKgMin = s.yieldKgPerM2Min * areaM2 * yieldFactor;
        r.yieldKgMax = s.yieldKgPerM2Max * areaM2 * yieldFactor;

        double kc = s.cropCoefficientMid > 0 ? s.cropCoefficientMid : 1.0;
        // Average Kc over the season is roughly 80% of mid-season Kc.
        r.waterLitres = et0MmPerDay * kc * 0.8 * r.daysToHarvest * areaM2;
        return r;
    }
}
