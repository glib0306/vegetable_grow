package com.vgi.domain.usecases;

import com.vgi.domain.models.PlantProblem;
import com.vgi.domain.models.Symptom;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The offline pest, disease and disorder library, read from the app's plant_health assets. */
public final class ProblemLibrary {
    public final Map<String, Symptom> symptoms = new LinkedHashMap<>();
    public final List<PlantProblem> problems = new ArrayList<>();

    public static ProblemLibrary parse(Reader symptomTsv, Reader problemTsv) throws IOException {
        ProblemLibrary lib = new ProblemLibrary();
        for (String[] c : rows(symptomTsv, 3)) {
            lib.symptoms.put(c[0], new Symptom(c[0], Symptom.Group.valueOf(c[1]), c[2]));
        }
        for (String[] c : rows(problemTsv, 14)) {
            PlantProblem p = new PlantProblem();
            p.code = c[0];
            p.type = PlantProblem.Type.valueOf(c[1]);
            p.name = c[2];
            p.cause = c[3];
            p.hostFamilies = "*".equals(c[4]) ? Collections.<String>emptyList() : list(c[4]);
            p.primary = list(c[5]);
            p.secondary = list(c[6]);
            p.lifeCycle = c[7];
            p.favouredBy = c[8];
            p.damage = c[9];
            p.monitoring = c[10];
            p.prevention = c[11];
            p.control = c[12];
            p.chemical = c[13];
            for (String s : p.primary) if (!lib.symptoms.containsKey(s)) throw new IOException("Unknown symptom " + s + " in " + p.code);
            for (String s : p.secondary) if (!lib.symptoms.containsKey(s)) throw new IOException("Unknown symptom " + s + " in " + p.code);
            lib.problems.add(p);
        }
        return lib;
    }

    private static List<String[]> rows(Reader r, int columns) throws IOException {
        List<String[]> out = new ArrayList<>();
        BufferedReader in = new BufferedReader(r);
        String line;
        while ((line = in.readLine()) != null) {
            if (line.trim().isEmpty() || line.startsWith("#")) continue;
            String[] c = line.split("\t", -1);
            if (c.length != columns) throw new IOException("Expected " + columns + " columns: " + line);
            out.add(c);
        }
        return out;
    }

    private static List<String> list(String s) {
        if (s.trim().isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableList(Arrays.asList(s.split("\\|")));
    }

    public PlantProblem find(String code) {
        for (PlantProblem p : problems) if (p.code.equals(code)) return p;
        return null;
    }

    /** Problems of a type (null = all) whose name, cause or symptoms contain the text, by name. */
    public List<PlantProblem> search(String text, PlantProblem.Type type) {
        String q = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        List<PlantProblem> out = new ArrayList<>();
        for (PlantProblem p : problems) {
            if (type != null && p.type != type) continue;
            if (!q.isEmpty()) {
                StringBuilder hay = new StringBuilder(p.name).append(' ').append(p.cause).append(' ').append(p.hostsLabel());
                for (String s : p.primary) hay.append(' ').append(symptoms.get(s).label);
                for (String s : p.secondary) hay.append(' ').append(symptoms.get(s).label);
                if (!hay.toString().toLowerCase(Locale.ROOT).contains(q)) continue;
            }
            out.add(p);
        }
        Collections.sort(out, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }
}
