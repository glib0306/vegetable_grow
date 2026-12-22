package com.vgi.domain.usecases;

import com.vgi.domain.models.Experiment;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Research trials: validation and the plain summary statistics shown for each treatment. No
 * significance test is made; the screen says how many plots each mean rests on.
 */
public final class ResearchRules {

    /** Fewer plots than this per treatment are flagged: differences may be chance. */
    public static final int MIN_REPLICATES = 3;
    public static final int MAX_TREATMENTS = 8;

    private ResearchRules() { }

    public static String validate(Experiment e) {
        if (e.title == null || e.title.trim().isEmpty()) return "Enter a title for the experiment.";
        if (e.title.trim().length() > 80) return "The title is too long; keep it to 80 characters.";
        if (e.hypothesis != null && e.hypothesis.length() > 500) return "The hypothesis is too long; keep it under 500 characters.";
        if (e.factor == null) return "Choose what the experiment compares.";
        return null;
    }

    public static String validateTreatment(String name, List<Experiment.Treatment> existing, boolean control) {
        if (name == null || name.trim().isEmpty()) return "Enter a name for the treatment.";
        if (name.trim().length() > 40) return "The treatment name is too long; keep it to 40 characters.";
        if (existing.size() >= MAX_TREATMENTS) return "An experiment can have at most " + MAX_TREATMENTS + " treatments.";
        for (Experiment.Treatment t : existing) {
            if (t.name.trim().equalsIgnoreCase(name.trim())) return "This experiment already has a treatment with that name.";
            if (control && t.control) return "This experiment already has a control (" + t.name + ").";
        }
        return null;
    }

    /** Why the batch cannot become a plot of the experiment, or null. */
    public static String validatePlot(Experiment e, long batchId) {
        for (Experiment.Treatment t : e.treatments) {
            for (Experiment.Plot p : t.plots) {
                if (p.batchId == batchId) return "This batch is already a plot of " + t.name + " in this experiment.";
            }
        }
        return null;
    }

    // ---- Statistics ----

    public static class Summary {
        public int n;
        public double mean = Double.NaN;
        public double sd = Double.NaN;
    }

    /** Mean and sample standard deviation of the recorded values (NaN values are left out). */
    public static Summary summarize(List<Experiment.Plot> plots, ToDoubleFunction<Experiment.Plot> value) {
        List<Double> v = new ArrayList<>();
        for (Experiment.Plot p : plots) {
            double x = value.applyAsDouble(p);
            if (!Double.isNaN(x)) v.add(x);
        }
        Summary s = new Summary();
        s.n = v.size();
        if (s.n == 0) return s;
        double sum = 0;
        for (double x : v) sum += x;
        s.mean = sum / s.n;
        if (s.n >= 2) {
            double sq = 0;
            for (double x : v) sq += (x - s.mean) * (x - s.mean);
            s.sd = Math.sqrt(sq / (s.n - 1));
        }
        return s;
    }

    /** Percentage difference of {@code value} from {@code control}; NaN when either is missing or the control is 0. */
    public static double differencePct(double value, double control) {
        if (Double.isNaN(value) || Double.isNaN(control) || control == 0) return Double.NaN;
        return (value - control) / control * 100;
    }

    public static Experiment.Treatment control(Experiment e) {
        for (Experiment.Treatment t : e.treatments) if (t.control) return t;
        return null;
    }

    /** Notes on how far the comparison can be trusted, for the screen and the report. */
    public static List<String> cautions(Experiment e) {
        List<String> out = new ArrayList<>();
        if (e.treatments.size() < 2) out.add("Add at least two treatments to compare.");
        if (control(e) == null && e.treatments.size() >= 2) out.add("No treatment is marked as the control, so differences are not shown in %.");
        int thin = 0;
        for (Experiment.Treatment t : e.treatments) if (t.plots.size() < MIN_REPLICATES) thin++;
        if (thin > 0) out.add(thin + (thin == 1 ? " treatment has" : " treatments have") + " fewer than " + MIN_REPLICATES
                + " plots. With so few replicates a difference may be chance; no statistical test is made.");
        boolean mixedCrops = false;
        String crop = null;
        for (Experiment.Treatment t : e.treatments) for (Experiment.Plot p : t.plots) {
            if (crop == null) crop = p.crop;
            else if (!crop.equals(p.crop)) mixedCrops = true;
        }
        if (mixedCrops && e.factor != Experiment.Factor.CULTIVAR) {
            out.add("The plots grow different crops, but the experiment compares " + e.factor.label.toLowerCase()
                    + ": the crop itself may explain the differences.");
        }
        return out;
    }
}
