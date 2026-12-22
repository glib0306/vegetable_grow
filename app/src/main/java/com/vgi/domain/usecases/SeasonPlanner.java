package com.vgi.domain.usecases;

import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.List;

/**
 * FR-015 seasonal planning from the grower's own monthly mean temperatures. Each day's temperature is
 * interpolated between mid-month means; the crop develops by degree days exactly as in Growth
 * Simulation. A sowing fails when the first week is below the crop's minimum (seeds do not come up), when
 * the mean stays 5 °C or more below that minimum for a run of days (frost or chilling damage likely), or
 * when it would not mature within the time limit. Day-to-day weather is not modelled.
 */
public final class SeasonPlanner {

    public enum Outcome { GOOD, HEAT, COLD, TOO_LONG }

    public static final class Run {
        public long sowDay;
        public long harvestDay = -1;
        public int days;
        public int heatDays;
        public Outcome outcome;
        public String reason;
    }

    /** Consecutive days with a mean below the crop's minimum that count as a cold loss. */
    public static final int COLD_RUN = 5;
    /** How far below the crop's minimum the mean must fall before a cold loss is counted, °C. */
    public static final double COLD_MARGIN = 5;
    /** Share of the cycle above the crop's maximum that counts as heat stress. */
    public static final double HEAT_SHARE = 0.2;

    private SeasonPlanner() { }

    // ---- Calendar arithmetic (no java.time below Android 8) ----

    /** {year, month 1–12, day} for days since 1970-01-01. */
    public static int[] civil(long epochDay) {
        long z = epochDay + 719468;
        long era = Math.floorDiv(z, 146097);
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long y = yoe + era * 400;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long d = doy - (153 * mp + 2) / 5 + 1;
        long m = mp < 10 ? mp + 3 : mp - 9;
        return new int[]{(int) (y + (m <= 2 ? 1 : 0)), (int) m, (int) d};
    }

    public static long epochDay(int y, int m, int d) {
        return LoggerCsv.epochDay(y, m, d);
    }

    static int daysInMonth(int y, int m) {
        return (int) (epochDay(m == 12 ? y + 1 : y, m == 12 ? 1 : m + 1, 1) - epochDay(y, m, 1));
    }

    /**
     * Mean temperature of a day, interpolated linearly between the means of the months on either side
     * (each month's mean placed at its middle).
     * @param monthly 12 monthly means, January first
     */
    public static double dailyTemp(double[] monthly, long epochDay) {
        int[] c = civil(epochDay);
        int y = c[0], m = c[1];
        double mid = (daysInMonth(y, m) + 1) / 2.0;
        int otherM, otherY;
        double t;
        if (c[2] >= mid) {
            otherM = m == 12 ? 1 : m + 1;
            otherY = m == 12 ? y + 1 : y;
            double span = daysInMonth(y, m) - mid + (daysInMonth(otherY, otherM) + 1) / 2.0;
            t = (c[2] - mid) / span;
        } else {
            otherM = m == 1 ? 12 : m - 1;
            otherY = m == 1 ? y - 1 : y;
            double prevMid = (daysInMonth(otherY, otherM) + 1) / 2.0;
            double span = daysInMonth(otherY, otherM) - prevMid + mid;
            t = (mid - c[2]) / span;
        }
        return monthly[m - 1] + (monthly[otherM - 1] - monthly[m - 1]) * t;
    }

    // ---- Simulation ----

    public static Run simulate(VegetableSpecies s, double[] monthly, long sowDay) {
        Run r = new Run();
        r.sowDay = sowDay;
        double need = GrowthSimulator.requiredGdd(s), gdd = 0;
        // Seeds need the first week at or above the crop's minimum to come up.
        double first = 0;
        for (int d = 0; d < 7; d++) first += dailyTemp(monthly, sowDay + d) / 7;
        if (first < s.tempMinC) {
            r.outcome = Outcome.COLD;
            r.days = 7;
            r.reason = "too cold for seeds to come up (about " + fmt(Math.round(first)) + " °C, needs " + fmt(s.tempMinC) + " °C or more)";
            return r;
        }
        // Growth slows near the minimum (degree days handle that); losses need a mean well below it,
        // where night frosts or chilling become likely.
        double kill = s.tempMinC - COLD_MARGIN;
        int coldRun = 0, limit = Math.max(365, (int) (s.daysToMaturityMax * 2.5));
        for (int d = 0; d < limit; d++) {
            double t = dailyTemp(monthly, sowDay + d);
            if (t < kill) {
                if (++coldRun >= COLD_RUN) {
                    r.outcome = Outcome.COLD;
                    r.days = d + 1;
                    r.reason = "frost or cold damage likely: mean temperatures fall below " + fmt(kill) + " °C about "
                            + (d + 1 - COLD_RUN + 1) + " days after sowing";
                    return r;
                }
            } else {
                coldRun = 0;
            }
            if (t > s.tempMaxC) r.heatDays++;
            gdd += GrowthSimulator.dailyGdd(s, t);
            if (gdd >= need) {
                r.days = d + 1;
                r.harvestDay = sowDay + d + 1;
                boolean hot = r.heatDays > HEAT_SHARE * r.days;
                r.outcome = hot ? Outcome.HEAT : Outcome.GOOD;
                r.reason = hot ? r.heatDays + " of " + r.days + " days above " + fmt(s.tempMaxC) + " °C (heat stress)" : null;
                return r;
            }
        }
        r.outcome = Outcome.TOO_LONG;
        r.days = limit;
        r.reason = "too cool to mature within " + limit + " days";
        return r;
    }

    /** One run per month, sowing on the 15th, for the 12 months starting with {@code fromDay}'s month. */
    public static List<Run> calendar(VegetableSpecies s, double[] monthly, long fromDay) {
        List<Run> out = new ArrayList<>();
        int[] c = civil(fromDay);
        int y = c[0], m = c[1];
        for (int i = 0; i < 12; i++) {
            out.add(simulate(s, monthly, epochDay(y, m, 15)));
            if (++m > 12) { m = 1; y++; }
        }
        return out;
    }

    /** {@code count} sowings {@code intervalDays} apart, from {@code firstDay}. */
    public static List<Run> succession(VegetableSpecies s, double[] monthly, long firstDay, int intervalDays, int count) {
        List<Run> out = new ArrayList<>();
        for (int i = 0; i < count; i++) out.add(simulate(s, monthly, firstDay + (long) i * intervalDays));
        return out;
    }

    public static String validateMonthly(double[] monthly) {
        if (monthly == null || monthly.length != 12) return "Enter a mean temperature for every month.";
        for (double t : monthly) if (Double.isNaN(t) || t < -40 || t > 45) return "Monthly means must be from -40 to 45 °C.";
        return null;
    }

    public static String validateSuccession(int intervalDays, int count) {
        if (intervalDays < 3 || intervalDays > 120) return "The interval must be from 3 to 120 days.";
        if (count < 2 || count > 26) return "Plan from 2 to 26 sowings.";
        return null;
    }

    static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(java.util.Locale.US, "%.1f", v);
    }
}
