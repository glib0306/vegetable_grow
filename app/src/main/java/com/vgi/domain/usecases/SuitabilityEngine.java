package com.vgi.domain.usecases;

import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.GrowingConditions;
import com.vgi.domain.models.SuitabilityResult;
import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Vegetable Suitability Engine and Environmental Suitability Engine (SRS 6.1, 6.3).
 * Rule based and transparent: every deduction comes with a written reason.
 * Unknown conditions (NaN) are skipped, not penalised.
 */
public final class SuitabilityEngine {

    private SuitabilityEngine() { }

    public static SuitabilityResult evaluate(VegetableSpecies s, GrowingConditions c) {
        SuitabilityResult r = new SuitabilityResult(s);

        // Temperature
        if (!Double.isNaN(c.minTempC) && c.minTempC < s.tempMinC) {
            double gap = s.tempMinC - c.minTempC;
            r.score -= gap >= 5 ? 40 : 20;
            r.warnings.add(fmt("Minimum temperature %.1f°C is below the %.1f°C limit.", c.minTempC, s.tempMinC));
            r.recommendations.add(c.environment.isControlledClimate()
                    ? "Raise night heating set-point." : "Delay planting or use row covers / a cold frame.");
            if (gap >= 8) r.blocking = true;
        }
        if (!Double.isNaN(c.maxTempC) && c.maxTempC > s.tempMaxC) {
            double gap = c.maxTempC - s.tempMaxC;
            r.score -= gap >= 5 ? 35 : 15;
            r.warnings.add(fmt("Maximum temperature %.1f°C exceeds the %.1f°C heat-stress limit.", c.maxTempC, s.tempMaxC));
            r.recommendations.add(c.environment.isControlledClimate()
                    ? "Increase ventilation or shading." : "Use shade cloth and mulch; plant in a cooler season.");
        }
        if (!Double.isNaN(c.avgTempC)
                && (c.avgTempC < s.tempOptLowC || c.avgTempC > s.tempOptHighC)) {
            r.score -= 10;
            r.warnings.add(fmt("Average temperature %.1f°C is outside the optimum %.0f–%.0f°C.",
                    c.avgTempC, s.tempOptLowC, s.tempOptHighC));
        }

        // Light
        if (!Double.isNaN(c.dli) && s.dliMin > 0 && c.dli < s.dliMin) {
            double ratio = c.dli / s.dliMin;
            r.score -= ratio < 0.5 ? 35 : 15;
            r.warnings.add(fmt("DLI %.1f mol/m²/day is below the %.1f needed.", c.dli, s.dliMin));
            r.recommendations.add("Add LED supplemental lighting or choose a sunnier position.");
        } else if (!Double.isNaN(c.lightHours) && c.lightHours < s.minLightHours) {
            double gap = s.minLightHours - c.lightHours;
            r.score -= gap >= 3 ? 35 : 15;
            r.warnings.add(fmt("%.1f h of light; this crop needs at least %.1f h.", c.lightHours, s.minLightHours));
            r.recommendations.add(c.environment == EnvironmentType.APARTMENT_BALCONY
                    ? "Use the sunniest side of the balcony or a grow light." : "Add supplemental lighting.");
        }

        // pH (not meaningful for aeroponic mist without a reading, so only if known)
        if (!Double.isNaN(c.ph) && (c.ph < s.phMin || c.ph > s.phMax)) {
            r.score -= 15;
            r.warnings.add(fmt("pH %.1f is outside the %.1f–%.1f range.", c.ph, s.phMin, s.phMax));
            r.recommendations.add(c.ph < s.phMin ? "Raise pH (lime, or pH-up in solution)."
                    : "Lower pH (sulfur, acidifying fertiliser, or pH-down in solution).");
        }

        // Environment fit
        if (c.environment.isSoilless() && !s.hydroponicSuitable) {
            r.score -= 40;
            r.blocking = true;
            r.warnings.add("This crop is not normally grown soilless.");
        }
        if (c.environment.isContainerBased() && !s.containerSuitable) {
            r.score -= 25;
            r.warnings.add("This crop is hard to grow well in containers.");
        }
        if (!Double.isNaN(c.containerLitres) && c.containerLitres < s.minContainerLitres) {
            r.score -= 30;
            r.blocking = c.containerLitres < s.minContainerLitres * 0.5;
            r.warnings.add(fmt("Container %.0f L is smaller than the %.0f L minimum.", c.containerLitres, s.minContainerLitres));
            r.recommendations.add(fmt("Use a container of at least %.0f L.", s.minContainerLitres));
        }
        if (!Double.isNaN(c.availableAreaM2) && s.inRowSpacingCm > 0 && s.rowSpacingCm > 0) {
            double footprint = s.inRowSpacingCm / 100.0 * s.rowSpacingCm / 100.0;
            if (c.availableAreaM2 < footprint) {
                r.score -= 30;
                r.blocking = true;
                r.warnings.add(fmt("Area %.2f m² is smaller than one plant's %.2f m² footprint.", c.availableAreaM2, footprint));
            }
        }

        // Season length
        if (c.seasonDaysRemaining >= 0 && c.seasonDaysRemaining < s.daysToMaturityMin) {
            r.score -= 30;
            r.warnings.add(fmt("Only %d days left in season; needs %d–%d days.",
                    c.seasonDaysRemaining, s.daysToMaturityMin, s.daysToMaturityMax));
            r.recommendations.add("Transplant established seedlings or choose a faster cultivar.");
        }

        r.score = Math.max(0, Math.min(100, r.score));
        return r;
    }

    /** Ranks all species for the conditions, best first. */
    public static List<SuitabilityResult> rank(List<VegetableSpecies> species, GrowingConditions c) {
        List<SuitabilityResult> out = new ArrayList<>();
        for (VegetableSpecies s : species) out.add(evaluate(s, c));
        Collections.sort(out, (a, b) -> {
            if (a.blocking != b.blocking) return a.blocking ? 1 : -1;
            return Integer.compare(b.score, a.score);
        });
        return out;
    }

    private static String fmt(String f, Object... args) {
        return String.format(Locale.US, f, args);
    }
}
