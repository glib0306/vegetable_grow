package com.vgi.domain.usecases;

import com.vgi.domain.models.PlantProblem;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * Ranks library entries by how well they explain the ticked symptoms (FR-022 symptom
 * classification and confidence). This is rule-based matching, not an image model: the score
 * says how well the description fits, never that the plant has been diagnosed.
 *
 * <p>For each entry, primary symptoms weigh 2 and secondary symptoms 1.
 * Coverage = weight of the entry's symptoms that were ticked / the entry's total weight.
 * Explained = share of the ticked symptoms that the entry includes.
 * Score = harmonic mean of the two, halved when no primary symptom was ticked, and multiplied by
 * 0.3 when the crop is not a usual host.
 */
public final class SymptomMatcher {
    public static final double MIN_SCORE = 0.15;

    private SymptomMatcher() { }

    public static final class Match {
        public final PlantProblem problem;
        public final double score;
        public final List<String> matched;
        public final boolean unusualHost;

        Match(PlantProblem problem, double score, List<String> matched, boolean unusualHost) {
            this.problem = problem;
            this.score = score;
            this.matched = matched;
            this.unusualHost = unusualHost;
        }

        public String confidence() { return SymptomMatcher.confidence(score); }
    }

    /** "Strong", "Possible" or "Weak": how well an entry's description fits the ticked signs. */
    public static String confidence(double score) {
        return score >= 0.6 ? "Strong" : score >= 0.35 ? "Possible" : "Weak";
    }

    public static double score(PlantProblem p, Collection<String> ticked, String family) {
        if (ticked.isEmpty()) return 0;
        int total = 2 * p.primary.size() + p.secondary.size(), got = 0, explained = 0;
        boolean primaryHit = false;
        for (String s : p.primary) if (ticked.contains(s)) { got += 2; explained++; primaryHit = true; }
        for (String s : p.secondary) if (ticked.contains(s)) { got += 1; explained++; }
        if (got == 0 || total == 0) return 0;
        double coverage = (double) got / total, share = (double) explained / ticked.size();
        double f = 2 * coverage * share / (coverage + share);
        if (!primaryHit) f *= 0.5;
        if (!p.hosts(family)) f *= 0.3;
        return f;
    }

    /** Best matches first, at most {@code limit}, only those scoring at least {@link #MIN_SCORE}. */
    public static List<Match> rank(List<PlantProblem> problems, Collection<String> ticked, String family, int limit) {
        List<Match> out = new ArrayList<>();
        for (PlantProblem p : problems) {
            double s = score(p, ticked, family);
            if (s < MIN_SCORE) continue;
            List<String> m = new ArrayList<>();
            for (String c : p.primary) if (ticked.contains(c)) m.add(c);
            for (String c : p.secondary) if (ticked.contains(c)) m.add(c);
            out.add(new Match(p, s, m, !p.hosts(family)));
        }
        Collections.sort(out, (a, b) -> {
            int c = Double.compare(b.score, a.score);
            return c != 0 ? c : a.problem.name.compareToIgnoreCase(b.problem.name);
        });
        return out.size() > limit ? new ArrayList<>(out.subList(0, limit)) : out;
    }
}
