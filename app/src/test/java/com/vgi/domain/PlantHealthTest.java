package com.vgi.domain;

import com.vgi.domain.models.PestRecord;
import com.vgi.domain.models.PlantProblem;
import com.vgi.domain.usecases.PestRules;
import com.vgi.domain.usecases.ProblemLibrary;
import com.vgi.domain.usecases.SymptomMatcher;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PlantHealthTest {
    private static ProblemLibrary lib;

    private static Reader asset(String name) throws Exception {
        File f = new File("src/main/assets/plant_health/" + name);
        if (!f.exists()) f = new File("app/src/main/assets/plant_health/" + name);
        return new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8);
    }

    @BeforeClass public static void load() throws Exception {
        lib = ProblemLibrary.parse(asset("symptoms.tsv"), asset("problems.tsv"));
    }

    private static String top(String family, String... symptoms) {
        List<SymptomMatcher.Match> m = SymptomMatcher.rank(lib.problems, Arrays.asList(symptoms), family, 5);
        return m.isEmpty() ? null : m.get(0).problem.code;
    }

    @Test public void libraryLoads() {
        assertEquals(47, lib.symptoms.size());
        assertEquals(39, lib.problems.size());
        assertNotNull(lib.find("early_blight"));
        for (PlantProblem p : lib.problems) assertFalse(p.code, p.primary.isEmpty());
    }

    @Test public void matcherRanksTheExpectedProblemFirst() {
        assertEquals("early_blight", top("Solanaceae", "spots_rings", "yellow_old"));
        assertEquals("spider_mites", top("Cucurbitaceae", "stippling", "webbing"));
        assertEquals("blossom_end_rot", top("Solanaceae", "blossom_end"));
        assertEquals("nitrogen_def", top(null, "yellow_old"));
    }

    @Test public void nonHostIsPenalised() {
        PlantProblem eb = lib.find("early_blight");
        double host = SymptomMatcher.score(eb, Arrays.asList("spots_rings"), "Solanaceae");
        double other = SymptomMatcher.score(eb, Arrays.asList("spots_rings"), "Brassicaceae");
        assertEquals(host * 0.3, other, 1e-9);
    }

    @Test public void noSymptomsNoMatches() {
        assertTrue(SymptomMatcher.rank(lib.problems, Arrays.<String>asList(), "Solanaceae", 5).isEmpty());
    }

    @Test public void searchFindsBySymptomText() {
        List<PlantProblem> r = lib.search("web", null);
        boolean mites = false;
        for (PlantProblem p : r) mites |= p.code.equals("spider_mites");
        assertTrue(mites);
        for (PlantProblem p : lib.search("", PlantProblem.Type.DEFICIENCY)) assertEquals(PlantProblem.Type.DEFICIENCY, p.type);
    }

    @Test public void recordRules() {
        PestRecord r = new PestRecord();
        r.day = 100;
        r.problemName = "Aphids";
        r.severity = 3;
        assertNull(PestRules.validate(r, 100));
        r.day = 101;
        assertNotNull(PestRules.validate(r, 100));
        r.day = 100;
        r.incidencePct = 120;
        assertNotNull(PestRules.validate(r, 100));
        r.incidencePct = 20;
        r.kind = PestRecord.Kind.TREATMENT;
        assertNotNull(PestRules.validate(r, 100));
        r.method = PestRecord.Method.MECHANICAL;
        r.treatment = "Hosed off";
        assertNull(PestRules.validate(r, 100));
    }

    private static PestRecord rec(PestRecord.Kind kind, String name, long day, int severity) {
        PestRecord r = new PestRecord();
        r.kind = kind;
        r.problemName = name;
        r.day = day;
        r.severity = severity;
        return r;
    }

    @Test public void currentProblems() {
        // Newest first, as the DAO returns them.
        List<PestRecord> recs = Arrays.asList(
                rec(PestRecord.Kind.TREATMENT, "Aphids", 100, 0),
                rec(PestRecord.Kind.OBSERVATION, "aphids ", 98, 4),
                rec(PestRecord.Kind.OBSERVATION, "Powdery mildew", 95, 2),
                rec(PestRecord.Kind.OBSERVATION, "Aphids", 90, 2),
                rec(PestRecord.Kind.OBSERVATION, "Powdery mildew", 88, 3),
                rec(PestRecord.Kind.OBSERVATION, "Cutworms", 50, 3));
        List<PestRules.Current> cur = PestRules.current(recs, 100);
        assertEquals(2, cur.size());                       // cutworms last seen 50 days ago
        assertEquals("aphids", cur.get(0).name.toLowerCase());
        assertEquals(1, cur.get(0).trend);                 // 2 -> 4 worse
        assertTrue(cur.get(0).treatedSince());
        assertEquals(-1, cur.get(1).trend);                // 3 -> 2 better
        assertFalse(cur.get(1).treatedSince());
    }
}
