package com.vgi.domain.learning;

import com.vgi.domain.models.UserAccount;

import java.util.HashMap;
import java.util.Map;

/** FR-030 the current user's quiz results and which practical exercises the farm's records show as done. */
public class LearningOverview {

    public static class Result {
        public int best;
        public int total;
        public int attempts;
        public long lastTakenAt;
    }

    public UserAccount user;
    /** By lesson code; a lesson never tried is absent. */
    public final Map<String, Result> results = new HashMap<>();
    /** How many matching records exist for each exercise. */
    public final Map<Lesson.Exercise, Integer> exerciseCounts = new HashMap<>();

    public boolean passed(Lesson l) {
        Result r = results.get(l.code);
        return r != null && Lessons.passed(r.best, r.total);
    }

    public boolean exerciseDone(Lesson l) {
        Integer n = exerciseCounts.get(l.exercise);
        return n != null && n > 0;
    }

    public int passedCount() {
        int n = 0;
        for (Lesson l : Lessons.ALL) if (passed(l)) n++;
        return n;
    }

    public int exercisesDone() {
        int n = 0;
        for (Lesson l : Lessons.ALL) if (exerciseDone(l)) n++;
        return n;
    }
}
