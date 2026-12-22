package com.vgi.domain.usecases;

import com.vgi.domain.models.GrowthObservation;

/** FR-017: checks a growth observation before it is saved. Returns null if acceptable, else a message. */
public final class ObservationRules {
    /** Generous upper bounds that still catch typing slips (an extra zero, cm typed as mm). */
    public static final double MAX_HEIGHT_CM = 1500, MAX_STEM_MM = 300;
    public static final int MAX_COUNT = 100_000;

    private ObservationRules() { }

    public static String check(GrowthObservation o, long plantingDay, long today) {
        if (o.epochDay > today) return "The date cannot be in the future.";
        if (o.epochDay < plantingDay) return "The date is before this batch was planted.";
        if (o.stage == null) return "Choose the growth stage.";
        if (!Double.isNaN(o.heightCm) && (o.heightCm < 0 || o.heightCm > MAX_HEIGHT_CM)) {
            return "Plant height must be between 0 and " + (int) MAX_HEIGHT_CM + " cm.";
        }
        if (!Double.isNaN(o.stemDiameterMm) && (o.stemDiameterMm < 0 || o.stemDiameterMm > MAX_STEM_MM)) {
            return "Stem diameter must be between 0 and " + (int) MAX_STEM_MM + " mm.";
        }
        if (o.leafCount > MAX_COUNT || o.flowerCount > MAX_COUNT || o.fruitCount > MAX_COUNT) {
            return "Counts look too large. Enter the average per plant.";
        }
        if (o.healthScore != -1 && (o.healthScore < 1 || o.healthScore > 5)) return "Health must be from 1 to 5.";
        return null;
    }
}
