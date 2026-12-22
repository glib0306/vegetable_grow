package com.vgi.domain.usecases;

import com.vgi.domain.models.SeedLot;
import com.vgi.domain.models.SeedlingCheck;
import com.vgi.domain.models.Sowing;

import java.util.List;
import java.util.Locale;

/** FR-016 nursery rules: seed stock, germination, seedling checks and transplanting. */
public final class NurseryRules {
    private NurseryRules() { }

    /** Default time from sowing to transplanting when the grower does not set one: five weeks. */
    public static final int DEFAULT_TRANSPLANT_DAYS = 35;
    public static final int MAX_NURSERY_DAYS = 120;
    /** Extra seed sown to allow for weak seedlings, as a share. */
    public static final double SPARE = 0.10;

    // ------------------------------------------------------------------ validation

    public static String validate(SeedLot l, long today) {
        if (l.speciesId <= 0) return "Choose the crop.";
        if (l.seedsReceived <= 0) return "Enter how many seeds the lot has (a whole number above 0).";
        if (l.seedsReceived > 1_000_000) return "Seeds must be at most 1,000,000 per lot.";
        if (l.receivedDay > today) return "The received date cannot be in the future.";
        if (!Double.isNaN(l.claimedGerminationPct) && (l.claimedGerminationPct <= 0 || l.claimedGerminationPct > 100)) {
            return "Packet germination must be above 0 and at most 100 %.";
        }
        if (l.useByDay != null && l.useByDay < l.receivedDay - 3650) return "The use-by date looks wrong.";
        return null;
    }

    /** @param lot the lot the seeds come from with its current stock, or null. */
    public static String validate(Sowing s, SeedLot lot, long today) {
        if (s.speciesId <= 0) return "Choose the crop.";
        if (s.seedsSown <= 0) return "Enter the seeds sown (a whole number above 0).";
        if (s.seedsSown > 100_000) return "Seeds sown must be at most 100,000.";
        if (s.sownDay > today) return "The sowing date cannot be in the future.";
        if (s.plannedTransplantDay <= s.sownDay) return "The transplant date must be after the sowing date.";
        if (s.plannedTransplantDay > s.sownDay + MAX_NURSERY_DAYS) {
            return "The transplant date must be within " + MAX_NURSERY_DAYS + " days of sowing.";
        }
        if (lot != null) {
            if (lot.speciesId != s.speciesId) return "That seed lot is for another crop.";
            if (s.sownDay < lot.receivedDay) return "The sowing date is before this seed lot was received.";
            if (s.seedsSown > lot.seedsLeft) {
                return "Only " + lot.seedsLeft + (lot.seedsLeft == 1 ? " seed is" : " seeds are") + " left in this lot.";
            }
        }
        return null;
    }

    public static String validate(SeedlingCheck c, Sowing s, long today) {
        if (c.day > today) return "The date cannot be in the future.";
        if (c.day < s.sownDay) return "The check cannot be before the sowing date.";
        if (c.germinated < 0) return "Enter the seedlings up (0 or more).";
        if (c.germinated > s.seedsSown) return "Seedlings up cannot be more than the " + s.seedsSown + " seeds sown.";
        if (c.trueLeaves > 20) return "True leaves must be at most 20.";
        if (!Double.isNaN(c.heightCm) && (c.heightCm < 0 || c.heightCm > 100)) return "Height must be between 0 and 100 cm.";
        if (c.quality < 0 || c.quality > 5) return "Choose a quality from 1 to 5.";
        return null;
    }

    public static String validateTransplant(Sowing s, int count, long day, long today) {
        if (s.status != Sowing.Status.GROWING) return "This sowing has already left the nursery.";
        if (day > today) return "The transplant date cannot be in the future.";
        if (day < s.sownDay) return "The transplant date cannot be before sowing.";
        if (count <= 0) return "Enter the seedlings transplanted (a whole number above 0).";
        int max = s.germinated >= 0 ? s.germinated : s.seedsSown;
        if (count > max) {
            return s.germinated >= 0 ? "Only " + max + " seedlings were counted at the last check. Add a check if more came up."
                    : "Seedlings transplanted cannot be more than the " + max + " seeds sown.";
        }
        return null;
    }

    // ------------------------------------------------------------------ figures

    /** Share of the seeds sown that came up, in %, NaN before the first check. */
    public static double germinationPct(Sowing s) {
        if (s.germinated < 0 || s.seedsSown <= 0) return Double.NaN;
        return 100.0 * s.germinated / s.seedsSown;
    }

    /** Days from sowing to the first seedling, -1 when none seen yet. */
    public static int daysToEmergence(Sowing s) {
        return s.firstEmergenceDay == null ? -1 : (int) (s.firstEmergenceDay - s.sownDay);
    }

    /** Germination over every checked sowing from a lot, weighted by seeds sown; NaN when none checked. */
    public static double lotGermination(SeedLot lot, List<Sowing> sowings) {
        long sown = 0, up = 0;
        for (Sowing s : sowings) {
            if (s.seedLotId == null || s.seedLotId != lot.id || s.germinated < 0) continue;
            sown += s.seedsSown;
            up += s.germinated;
        }
        return sown == 0 ? Double.NaN : 100.0 * up / sown;
    }

    /** A short remark on a lot's germination and date, or null when there is nothing to say. */
    public static String lotRemark(SeedLot lot, double measuredPct, long today) {
        StringBuilder b = new StringBuilder();
        if (lot.useByDay != null && lot.useByDay < today) {
            b.append("Past its use-by date: test a few seeds on damp paper before relying on it.");
        }
        if (!Double.isNaN(measuredPct) && !Double.isNaN(lot.claimedGerminationPct)
                && measuredPct < lot.claimedGerminationPct - 15) {
            if (b.length() > 0) b.append(' ');
            b.append("Germination here (").append(pct(measuredPct)).append(") is well below the packet's ")
                    .append(pct(lot.claimedGerminationPct))
                    .append(": check the seed's age and storage, the medium's moisture and its temperature.");
        }
        return b.length() == 0 ? null : b.toString();
    }

    /**
     * Seeds to sow for a number of plants at a germination rate, with {@link #SPARE} extra to allow
     * for weak seedlings. Returns -1 when the rate is unknown or not positive.
     */
    public static int seedsFor(int plants, double germinationPct) {
        if (plants <= 0 || Double.isNaN(germinationPct) || germinationPct <= 0) return -1;
        return (int) Math.ceil(plants / (germinationPct / 100.0) * (1 + SPARE) - 1e-9);
    }

    /** Days until the planned transplant, negative when overdue. */
    public static long daysToTransplant(Sowing s, long today) {
        return s.plannedTransplantDay - today;
    }

    static String pct(double v) {
        return String.format(Locale.ROOT, "%.0f %%", v);
    }
}
