package com.vgi.domain.usecases;

import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.GrowingUnit;
import com.vgi.domain.models.SiteOverview;
import com.vgi.domain.models.SiteProfile;
import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** FR-006 to FR-011 and FR-015 checks and figures for a location's profile, units and rotation. */
public final class SiteRules {

    /** General guidance: wait this many years before the same plant family returns to the same soil. */
    public static final int ROTATION_YEARS = 3;
    private static final int DAYS_PER_YEAR = 365;

    private SiteRules() { }

    public static String validate(SiteProfile p) {
        if (bad(p.sunHours, 0, 24)) return "Sun hours must be from 0 to 24.";
        if (bad(p.waterStorageL, 0, 1_000_000)) return "Water storage must be from 0 to 1,000,000 L.";
        if (bad(p.lightWatts, 0, 1_000_000)) return "Light power must be from 0 to 1,000,000 W.";
        if (bad(p.lightHours, 0, 24)) return "Light hours must be from 0 to 24.";
        if (bad(p.kwhPrice, 0, 100)) return "The electricity price must be from 0 to 100 per kWh.";
        if (bad(p.maxLoadKgM2, 0, 10_000)) return "The load limit must be from 0 to 10,000 kg/m².";
        if (p.notes != null && p.notes.length() > 500) return "Notes are too long; keep them under 500 characters.";
        return null;
    }

    public static String validate(GrowingUnit u) {
        if (u.kind == null) return "Choose what kind of unit this is.";
        if (u.name == null || u.name.trim().isEmpty()) return "Enter a name, e.g. Bed 1.";
        if (u.name.trim().length() > 40) return "The name is too long; keep it to 40 characters.";
        if (bad(u.lengthM, 0.01, 10_000) || bad(u.widthM, 0.01, 10_000)) return "Length and width must be from 0.01 to 10,000 m.";
        if (Double.isNaN(u.lengthM) != Double.isNaN(u.widthM)) return "Enter both length and width, or neither.";
        if (bad(u.volumeL, 0.1, 100_000)) return "The volume must be from 0.1 to 100,000 L.";
        if (u.quantity < 1 || u.quantity > 10_000) return "The quantity must be from 1 to 10,000.";
        if (u.levels < 1 || u.levels > 50) return "Levels must be from 1 to 50.";
        if (u.kind.counted && Double.isNaN(u.volumeL) && Double.isNaN(u.lengthM)) {
            return "Enter the volume of one " + (u.kind == GrowingUnit.Kind.TRAY ? "tray" : "container") + ", or its size.";
        }
        if (!u.kind.counted && Double.isNaN(u.lengthM)) return "Enter the length and width.";
        return null;
    }

    private static boolean bad(double v, double min, double max) {
        return !Double.isNaN(v) && (v < min || v > max);
    }

    /** Grow-light energy per day, kWh; NaN when watts or hours are missing. */
    public static double kwhPerDay(SiteProfile p) {
        if (Double.isNaN(p.lightWatts) || Double.isNaN(p.lightHours)) return Double.NaN;
        return p.lightWatts * p.lightHours / 1000.0;
    }

    public static double growingArea(List<GrowingUnit> units) {
        double sum = 0;
        for (GrowingUnit u : units) if (!Double.isNaN(u.growingAreaM2())) sum += u.growingAreaM2();
        return sum;
    }

    public static double footprint(List<GrowingUnit> units) {
        double sum = 0;
        for (GrowingUnit u : units) if (!Double.isNaN(u.footprintM2())) sum += u.footprintM2();
        return sum;
    }

    public static double containerVolume(List<GrowingUnit> units) {
        double sum = 0;
        for (GrowingUnit u : units) if (!Double.isNaN(u.totalVolumeL())) sum += u.totalVolumeL();
        return sum;
    }

    /** Rotation applies to soil that stays in place, not to fresh potting mix or nutrient solution. */
    public static boolean rotationApplies(EnvironmentType e) {
        return !e.isContainerBased() && !e.isSoilless() && e != EnvironmentType.VERTICAL_FARM;
    }

    /**
     * Plant families grown here within the rotation period, with the last planting day of each, for a
     * site whose soil stays in place.
     */
    public static Map<String, Long> recentFamilies(List<SiteOverview.Planting> history, long today) {
        Map<String, Long> out = new LinkedHashMap<>();
        for (SiteOverview.Planting p : history) {
            if (p.family == null || today - p.plantingDay > ROTATION_YEARS * DAYS_PER_YEAR) continue;
            Long seen = out.get(p.family);
            if (seen == null || p.plantingDay > seen) out.put(p.family, p.plantingDay);
        }
        return out;
    }

    /** A warning for planting {@code family} here today, or null. */
    public static String rotationWarning(EnvironmentType e, List<SiteOverview.Planting> history, String family, long today) {
        if (!rotationApplies(e) || family == null) return null;
        Long last = recentFamilies(history, today).get(family);
        if (last == null) return null;
        long months = Math.max(1, Math.round((last + ROTATION_YEARS * DAYS_PER_YEAR - today) / 30.4));
        long ago = today - last;
        return family + " was planted here " + (ago == 0 ? "today" : ago == 1 ? "yesterday" : ago + " days ago") + ". Pests and diseases of this family build up in "
                + "the soil, so a " + ROTATION_YEARS + "-year rotation is the usual advice: grow another family here and "
                + "this one elsewhere, or use a container with fresh mix. This family is due back here in about "
                + months + " months.";
    }

    /** Crops whose light need fits the site's sun hours, best margin first. */
    public static List<VegetableSpecies> fitsSun(List<VegetableSpecies> all, double sunHours) {
        List<VegetableSpecies> out = new ArrayList<>();
        if (Double.isNaN(sunHours)) return out;
        for (VegetableSpecies s : all) if (s.minLightHours <= sunHours) out.add(s);
        out.sort((a, b) -> Double.compare(b.minLightHours, a.minLightHours));
        return out;
    }
}
