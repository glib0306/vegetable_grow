package com.vgi.domain.usecases;

/** Converts a batch's planting and expected-harvest dates into progress and a growth stage. */
public final class CropProgress {

    public enum Stage { GERMINATION, SEEDLING, VEGETATIVE, FLOWERING, FRUITING, MATURITY, READY }

    private CropProgress() { }

    /** 0..1 share of the crop cycle that has elapsed. */
    public static double fraction(long plantingDay, long harvestDay, long today) {
        long total = harvestDay - plantingDay;
        if (total <= 0) return 1;
        return Math.max(0, Math.min(1, (today - plantingDay) / (double) total));
    }

    /** Same stage boundaries as {@link GrowthSimulator}. */
    public static Stage stage(double fraction) {
        if (fraction >= 1) return Stage.READY;
        if (fraction >= 0.90) return Stage.MATURITY;
        if (fraction >= 0.65) return Stage.FRUITING;
        if (fraction >= 0.50) return Stage.FLOWERING;
        if (fraction >= 0.20) return Stage.VEGETATIVE;
        if (fraction >= 0.08) return Stage.SEEDLING;
        return Stage.GERMINATION;
    }

    public static String label(Stage s) {
        switch (s) {
            case GERMINATION: return "Germination";
            case SEEDLING: return "Seedling";
            case VEGETATIVE: return "Vegetative";
            case FLOWERING: return "Flowering";
            case FRUITING: return "Fruiting / bulking";
            case MATURITY: return "Maturity";
            default: return "Ready to harvest";
        }
    }
}
