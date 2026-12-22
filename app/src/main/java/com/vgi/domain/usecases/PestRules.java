package com.vgi.domain.usecases;

import com.vgi.domain.models.PestRecord;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Validation for scouting and treatment records (FR-023). */
public final class PestRules {
    private PestRules() { }

    public static String validate(PestRecord r, long today) {
        if (r.day > today) return "The date cannot be in the future.";
        if (r.problemName == null || r.problemName.trim().isEmpty()) return "Choose the pest or disease, or type its name.";
        if (r.severity < 0 || r.severity > 5) return "Severity must be from 1 to 5.";
        if (!Double.isNaN(r.incidencePct) && (r.incidencePct < 0 || r.incidencePct > 100)) {
            return "Plants affected must be between 0 and 100 %.";
        }
        if (!Double.isNaN(r.count) && r.count < 0) return "The count cannot be negative.";
        if (r.kind == PestRecord.Kind.TREATMENT) {
            if (r.method == null) return "Choose the kind of treatment.";
            if (r.treatment == null || r.treatment.trim().isEmpty()) return "Describe what was done.";
        }
        return null;
    }

    /** Days a sighting stays "current" without a newer one. */
    public static final int CURRENT_DAYS = 30;

    /** A problem seen at a location recently, with how it is going. */
    public static final class Current {
        public String name, code;
        public PestRecord lastSeen;
        /** The latest treatment for it, or null. */
        public PestRecord lastTreatment;
        /** +1 worse, -1 better, 0 same or unknown, from the last two severities recorded. */
        public int trend;

        /** True when it was treated after the last sighting, so the next check shows if it worked. */
        public boolean treatedSince() { return lastTreatment != null && lastTreatment.day >= lastSeen.day; }
    }

    /**
     * Problems with a sighting in the last {@link #CURRENT_DAYS} days, most recent first.
     *
     * @param records newest first, as the DAO returns them
     */
    public static List<Current> current(List<PestRecord> records, long today) {
        Map<String, Current> map = new LinkedHashMap<>();
        Map<String, Integer> prevSeverity = new LinkedHashMap<>();
        for (PestRecord r : records) {
            String key = r.problemName.trim().toLowerCase(Locale.ROOT);
            if (r.kind == PestRecord.Kind.OBSERVATION) {
                Current c = map.get(key);
                if (c == null) {
                    if (r.day < today - CURRENT_DAYS) continue;
                    c = new Current();
                    c.name = r.problemName.trim();
                    c.code = r.problemCode;
                    c.lastSeen = r;
                    map.put(key, c);
                } else if (!prevSeverity.containsKey(key) && r.severity > 0 && c.lastSeen.severity > 0) {
                    prevSeverity.put(key, r.severity);
                    c.trend = Integer.compare(c.lastSeen.severity, r.severity);
                }
            }
        }
        for (PestRecord r : records) {
            if (r.kind != PestRecord.Kind.TREATMENT) continue;
            Current c = map.get(r.problemName.trim().toLowerCase(Locale.ROOT));
            if (c != null && c.lastTreatment == null) c.lastTreatment = r;
        }
        return new ArrayList<>(map.values());
    }
}
