package com.vgi.domain.usecases;

import com.vgi.domain.models.HydroSystem;
import com.vgi.domain.models.ReservoirEvent;

import java.util.List;
import java.util.Locale;

/** FR-012 / FR-013 rules: system and reservoir records, solution-change timing and misting cycle. */
public final class HydroRules {
    private HydroRules() { }

    /** General guidance: most growers replace the whole solution every one to two weeks. */
    public static final int CHANGE_DAYS = 14;
    /** General guidance: roots in an aeroponic chamber start to dry when misting stops for longer than this. */
    public static final int MAX_MIST_OFF_SEC = 300;

    public static String validate(HydroSystem s) {
        if (s.locationId <= 0) return "Choose the location of the system.";
        if (s.name == null || s.name.trim().isEmpty()) return "Give the system a name.";
        if (Double.isNaN(s.reservoirLitres) || s.reservoirLitres < 0.5 || s.reservoirLitres > 100_000) {
            return "Reservoir volume must be between 0.5 and 100,000 litres.";
        }
        if (s.sites < 0 || s.sites > 10_000) return "Plant sites must be between 0 and 10,000.";
        if (s.type.misting) {
            if (s.mistOnSec < 1 || s.mistOnSec > 600) return "Misting on-time must be between 1 and 600 seconds.";
            if (s.mistOffSec < 1 || s.mistOffSec > 3600) return "Misting off-time must be between 1 and 3600 seconds.";
        }
        return null;
    }

    public static String validate(ReservoirEvent e, HydroSystem s, long today) {
        if (e.day > today) return "The date cannot be in the future.";
        boolean needsLitres = e.kind == ReservoirEvent.Kind.CHANGE || e.kind == ReservoirEvent.Kind.TOP_UP;
        if (needsLitres && (Double.isNaN(e.litres) || e.litres <= 0)) return "Enter the litres of solution added.";
        if (!Double.isNaN(e.litres) && (e.litres <= 0 || e.litres > 100_000)) return "Litres must be above 0 and at most 100,000.";
        if (e.kind == ReservoirEvent.Kind.CHANGE && e.litres > s.reservoirLitres * 1.5) {
            return "A full change of " + num(e.litres) + " L is far more than the " + num(s.reservoirLitres)
                    + " L reservoir. Check the litres or the system's volume.";
        }
        if (!Double.isNaN(e.phAfter) && (e.phAfter < 0 || e.phAfter > 14)) return "pH must be between 0 and 14.";
        if (!Double.isNaN(e.ecAfter) && (e.ecAfter < 0 || e.ecAfter > 20)) return "EC must be between 0 and 20 mS/cm.";
        if (e.kind == ReservoirEvent.Kind.ROOT_CHECK && (e.roots < 1 || e.roots > 5)) return "Choose how the roots look.";
        return null;
    }

    public static final class Status {
        public final EnvRules.Level level;
        public final String message;
        /** Day of the last full change, null when none. */
        public final Long lastChange;
        public final double toppedUpSince;

        Status(EnvRules.Level level, String message, Long lastChange, double toppedUpSince) {
            this.level = level;
            this.message = message;
            this.lastChange = lastChange;
            this.toppedUpSince = toppedUpSince;
        }
    }

    /** Solution-change status from events, newest first. */
    public static Status status(HydroSystem s, List<ReservoirEvent> newestFirst, long today) {
        Long last = null;
        double topped = 0;
        for (ReservoirEvent e : newestFirst) {
            if (e.kind == ReservoirEvent.Kind.CHANGE) {
                last = e.day;
                break;
            }
            if (e.kind == ReservoirEvent.Kind.TOP_UP && !Double.isNaN(e.litres)) topped += e.litres;
        }
        if (last == null) {
            return new Status(EnvRules.Level.INFO, "No full change recorded yet. Record the first fill as a full change.", null, topped);
        }
        long days = today - last;
        String ago = days == 0 ? "today" : days == 1 ? "yesterday" : days + " days ago";
        if (topped >= s.reservoirLitres) {
            return new Status(EnvRules.Level.CAUTION, "Topped up with " + num(topped) + " L since the last change (" + ago
                    + "), as much as the reservoir holds or more: salts build up, so change the whole solution.", last, topped);
        }
        if (days > CHANGE_DAYS) {
            return new Status(EnvRules.Level.CAUTION, "Last full change " + ago + ". Most growers change the solution every "
                    + "1–2 weeks (general guidance).", last, topped);
        }
        return new Status(EnvRules.Level.GOOD, "Solution changed " + ago
                + (topped > 0 ? ", topped up with " + num(topped) + " L since." : "."), last, topped);
    }

    /** The newest root check, or null. */
    public static ReservoirEvent lastRootCheck(List<ReservoirEvent> newestFirst) {
        for (ReservoirEvent e : newestFirst) if (e.kind == ReservoirEvent.Kind.ROOT_CHECK) return e;
        return null;
    }

    /** A remark on the misting cycle, or null when it is within general guidance. */
    public static String mistingRemark(HydroSystem s) {
        if (!s.type.misting || s.mistOffSec <= 0) return null;
        if (s.mistOffSec > MAX_MIST_OFF_SEC) {
            return "Misting stops for " + (s.mistOffSec / 60) + " min " + (s.mistOffSec % 60) + " s at a time; roots can start "
                    + "to dry after about 5 minutes (general guidance).";
        }
        return null;
    }

    static String num(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.1f", v);
    }
}
