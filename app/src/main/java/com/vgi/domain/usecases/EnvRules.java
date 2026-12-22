package com.vgi.domain.usecases;

import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvOverview;
import com.vgi.domain.models.EnvReading;
import com.vgi.domain.models.EnvironmentType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * FR-024 environmental monitoring: checks readings, derives daily light integral and vapour pressure deficit,
 * and compares the latest values with what the crops growing at the location need.
 *
 * Crop-based targets (air temperature, DLI, soil pH) come from the species data. The rest are general
 * guidance for vegetables and are labelled as such.
 */
public final class EnvRules {
    private EnvRules() { }

    /** A reading older than this is shown as out of date. */
    public static final int STALE_DAYS = 7;

    public static final double VPD_LOW = 0.4, VPD_HIGH = 1.6;
    public static final double SOLUTION_PH_LOW = 5.5, SOLUTION_PH_HIGH = 6.5;
    public static final double WATER_TEMP_LOW = 18, WATER_TEMP_HIGH = 24;
    public static final double CO2_LOW = 350, CO2_HIGH = 1500, CO2_PEOPLE_LIMIT = 5000;
    public static final double AIR_LOW = 0.3, AIR_HIGH = 1.0;
    public static final double RH_LOW = 40, RH_HIGH = 85;

    public enum Level { GOOD, CAUTION, ALERT, INFO }

    public static final class Assessment {
        public final Level level;
        public final String message;

        Assessment(Level level, String message) {
            this.level = level;
            this.message = message;
        }
    }

    // ------------------------------------------------------------------ validation

    public static String validate(EnvReading r, long today) {
        if (r.metric == null) return "Choose what was measured.";
        if (Double.isNaN(r.value)) return "Enter a value for " + r.metric.label().toLowerCase(Locale.ROOT) + ".";
        if (r.value < r.metric.min || r.value > r.metric.max) {
            return r.metric.label() + " must be between " + num(r.metric.min) + " and " + num(r.metric.max)
                    + (r.metric.unit().isEmpty() ? "" : " " + r.metric.unit()) + ".";
        }
        if (r.day > today) return "The date cannot be in the future.";
        if (r.minute < 0 || r.minute > 1439) return "Choose a time of day.";
        return null;
    }

    /** Checks a set of readings saved together. */
    public static String validate(List<EnvReading> log, long today) {
        if (log == null || log.isEmpty()) return "Enter at least one reading.";
        for (EnvReading r : log) {
            String err = validate(r, today);
            if (err != null) return err;
        }
        return null;
    }

    public static String validateLightHours(double hours) {
        if (Double.isNaN(hours)) return null;
        if (hours <= 0 || hours > 24) return "Light hours must be more than 0 and at most 24.";
        return null;
    }

    // ------------------------------------------------------------------ derived values

    /** Daily light integral in mol/m²/day from an average PPFD held for the given hours. */
    public static double dli(double ppfd, double hours) {
        return ppfd * hours * 3600 / 1_000_000.0;
    }

    /** Saturation vapour pressure in kPa (Tetens, as in FAO-56). */
    public static double saturation(double tempC) {
        return 0.6108 * Math.exp(17.27 * tempC / (tempC + 237.3));
    }

    /** Vapour pressure deficit of the air in kPa. */
    public static double vpd(double tempC, double rhPct) {
        return saturation(tempC) * (1 - rhPct / 100.0);
    }

    /** Newest reading of each metric. Expects readings newest first. */
    public static Map<EnvMetric, EnvReading> latest(List<EnvReading> newestFirst) {
        Map<EnvMetric, EnvReading> out = new EnumMap<>(EnvMetric.class);
        for (EnvReading r : newestFirst) if (!out.containsKey(r.metric)) out.put(r.metric, r);
        return out;
    }

    /**
     * VPD from the newest air temperature and humidity taken at the same time, or NaN when the newest
     * pair was not taken together.
     */
    public static double latestVpd(Map<EnvMetric, EnvReading> latest) {
        EnvReading t = latest.get(EnvMetric.AIR_TEMP), h = latest.get(EnvMetric.HUMIDITY);
        if (t == null || h == null || t.time() != h.time()) return Double.NaN;
        return vpd(t.value, h.value);
    }

    /** Readings saved together (same time stamp and location), in the order given. */
    public static List<List<EnvReading>> entries(List<EnvReading> readings) {
        Map<String, List<EnvReading>> groups = new LinkedHashMap<>();
        for (EnvReading r : readings) {
            String key = r.locationId + ":" + r.createdAt + ":" + r.time();
            List<EnvReading> g = groups.get(key);
            if (g == null) groups.put(key, g = new ArrayList<>());
            g.add(r);
        }
        List<List<EnvReading>> out = new ArrayList<>(groups.values());
        for (List<EnvReading> g : out) Collections.sort(g, (a, b) -> a.metric.compareTo(b.metric));
        return out;
    }

    /** One metric's readings from the last {@code days} days, oldest first. */
    public static List<EnvReading> series(List<EnvReading> readings, EnvMetric metric, long today, int days) {
        List<EnvReading> out = new ArrayList<>();
        for (EnvReading r : readings) if (r.metric == metric && r.day > today - days && r.day <= today) out.add(r);
        Collections.sort(out, (a, b) -> Long.compare(a.time(), b.time()));
        return out;
    }

    // ------------------------------------------------------------------ assessment

    public static Assessment assess(EnvMetric m, double v, List<EnvOverview.Crop> crops, EnvironmentType env) {
        boolean soilless = env != null && env.isSoilless();
        switch (m) {
            case AIR_TEMP: return airTemp(v, crops);
            case HUMIDITY:
                if (v > RH_HIGH) return caution("Above " + num(RH_HIGH) + " %: leaves stay wet longer and fungal disease is more likely.");
                if (v < RH_LOW) return caution("Below " + num(RH_LOW) + " %: plants lose water fast; watch for wilting and spider mites.");
                return good("Within " + num(RH_LOW) + "–" + num(RH_HIGH) + " % (general guidance).");
            case PPFD:
                return info("A spot reading. Crops respond to the day's total light, the DLI.");
            case DLI: return dli(v, crops);
            case CO2:
                if (v > CO2_PEOPLE_LIMIT) return alert("Above " + num(CO2_PEOPLE_LIMIT) + " ppm, the usual workplace limit for people. Ventilate before working inside.");
                if (v > CO2_HIGH) return caution("Above " + num(CO2_HIGH) + " ppm most vegetables gain little more growth.");
                if (v < CO2_LOW) return caution("Below outdoor air (about 420 ppm): plants in a closed space have used it up. Ventilate.");
                return good("Within " + num(CO2_LOW) + "–" + num(CO2_HIGH) + " ppm (outdoor air to typical enrichment).");
            case SOIL_MOISTURE:
                return info("Meters differ by type and medium. Compare with your own readings before and after watering.");
            case WATER_TEMP:
                if (v > WATER_TEMP_HIGH) return caution("Above " + num(WATER_TEMP_HIGH) + " °C the solution holds less oxygen and root rot is more likely.");
                if (v < WATER_TEMP_LOW) return caution("Below " + num(WATER_TEMP_LOW) + " °C roots take up water and nutrients more slowly.");
                return good("Within " + num(WATER_TEMP_LOW) + "–" + num(WATER_TEMP_HIGH) + " °C for a nutrient solution (general guidance).");
            case PH: return ph(v, crops, soilless);
            case EC:
                if (!soilless) return info("Soil EC depends on how it was measured; the Soil & Fertilizer screen judges salinity from a soil test.");
                if (v < 0.5) return caution("A very weak solution (below 0.5 mS/cm). Most vegetables need about 1–2.5 (leafy) or 2–4 (fruiting).");
                if (v > 4) return caution("A strong solution (above 4 mS/cm): risk of salt stress and leaf tip burn.");
                return info("Leafy crops usually take about 1–2.5 mS/cm and fruiting crops 2–4; follow your nutrient's chart.");
            case AIR_SPEED:
                if (env != null && !env.isControlledClimate()) return info("Wind outdoors is recorded only.");
                if (v < AIR_LOW) return caution("Still air (below " + num(AIR_LOW) + " m/s): a humid layer stays on the leaves and disease is more likely.");
                if (v > AIR_HIGH) return caution("Strong air movement (above " + num(AIR_HIGH) + " m/s) dries plants and can damage leaves.");
                return good("Within " + num(AIR_LOW) + "–" + num(AIR_HIGH) + " m/s across the canopy (general guidance).");
            default:
                return info("Recorded only.");
        }
    }

    public static Assessment assessVpd(double kPa) {
        if (kPa < VPD_LOW) return caution("Very humid air: plants transpire little and disease is more likely. Ventilate or warm the air.");
        if (kPa > VPD_HIGH) return caution("Dry air: plants may close their pores and wilt. Raise humidity or shade.");
        return good("Within " + num(VPD_LOW) + "–" + num(VPD_HIGH) + " kPa (general guidance).");
    }

    private static Assessment airTemp(double v, List<EnvOverview.Crop> crops) {
        if (crops.isEmpty()) return info("No crop growing here to compare with.");
        EnvOverview.Crop coldest = crops.get(0), hottest = crops.get(0);
        double lo = -Double.MAX_VALUE, hi = Double.MAX_VALUE, wideLo = Double.MAX_VALUE, wideHi = -Double.MAX_VALUE;
        for (EnvOverview.Crop c : crops) {
            if (c.tempMin > coldest.tempMin) coldest = c;
            if (c.tempMax < hottest.tempMax) hottest = c;
            lo = Math.max(lo, c.tempOptLow);
            hi = Math.min(hi, c.tempOptHigh);
            wideLo = Math.min(wideLo, c.tempOptLow);
            wideHi = Math.max(wideHi, c.tempOptHigh);
        }
        if (v < coldest.tempMin) return alert("Too cold for " + coldest.name + ": growth stops below " + num(coldest.tempMin) + " °C.");
        if (v > hottest.tempMax) return alert("Heat stress for " + hottest.name + " above " + num(hottest.tempMax) + " °C.");
        boolean common = lo <= hi;
        double a = common ? lo : wideLo, b = common ? hi : wideHi;
        String range = num(a) + "–" + num(b) + " °C";
        String whose = crops.size() == 1 ? crops.get(0).name + "'s optimum " : common ? "the optimum of the crops here, " : "the crops' optimum ranges, which do not overlap: ";
        if (v < a) return caution("Below " + whose + range + ".");
        if (v > b) return caution("Above " + whose + range + ".");
        return good("Within " + whose + range + ".");
    }

    private static Assessment dli(double v, List<EnvOverview.Crop> crops) {
        EnvOverview.Crop most = null;
        for (EnvOverview.Crop c : crops) if (c.dliMin > 0 && (most == null || c.dliMin > most.dliMin)) most = c;
        if (most == null) return info("No crop growing here to compare with.");
        if (v < most.dliMin) {
            return caution("Below the " + num(most.dliMin) + " mol/m²/day " + most.name
                    + " needs: expect slower growth and lower yield. More light or longer light hours help.");
        }
        return good("Meets the " + num(most.dliMin) + " mol/m²/day " + (crops.size() == 1 ? most.name + " needs." : "the crops here need."));
    }

    private static Assessment ph(double v, List<EnvOverview.Crop> crops, boolean soilless) {
        if (soilless) {
            if (v < SOLUTION_PH_LOW || v > SOLUTION_PH_HIGH) {
                return caution("Outside " + num(SOLUTION_PH_LOW) + "–" + num(SOLUTION_PH_HIGH)
                        + ", the usual range for a nutrient solution: some nutrients become hard to take up.");
            }
            return good("Within " + num(SOLUTION_PH_LOW) + "–" + num(SOLUTION_PH_HIGH) + " for a nutrient solution.");
        }
        if (crops.isEmpty()) return info("No crop growing here to compare with.");
        double lo = -Double.MAX_VALUE, hi = Double.MAX_VALUE;
        for (EnvOverview.Crop c : crops) {
            lo = Math.max(lo, c.phMin);
            hi = Math.min(hi, c.phMax);
        }
        if (lo > hi) return info("The crops here prefer pH ranges that do not overlap.");
        String range = num(lo) + "–" + num(hi);
        String who = crops.size() == 1 ? crops.get(0).name + " prefers" : "the crops here prefer";
        if (v < lo) return caution("More acid than the pH " + range + " " + who + ". The Soil & Fertilizer screen has liming advice.");
        if (v > hi) return caution("More alkaline than the pH " + range + " " + who + ".");
        return good("Within pH " + range + (crops.size() == 1 ? " for " + crops.get(0).name + "." : " for the crops here."));
    }

    private static Assessment good(String m) { return new Assessment(Level.GOOD, m); }
    private static Assessment caution(String m) { return new Assessment(Level.CAUTION, m); }
    private static Assessment alert(String m) { return new Assessment(Level.ALERT, m); }
    private static Assessment info(String m) { return new Assessment(Level.INFO, m); }

    static String num(double v) {
        if (v == Math.rint(v)) return String.valueOf((long) v);
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
