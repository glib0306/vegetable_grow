package com.vgi.domain.report;

import com.vgi.domain.models.Experiment;
import com.vgi.domain.usecases.ResearchRules;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.function.ToDoubleFunction;

/** A research report for one experiment: setup, the summary per treatment, every plot, and the cautions. */
public final class ResearchReport {

    private ResearchReport() { }

    public static Report build(Experiment e, long today) {
        Report r = new Report("Research report: " + e.title);
        r.meta.add("Generated " + iso(today));
        r.meta.add("Compares: " + e.factor.label + " · started " + iso(e.startDay) + (e.closed ? " · closed" : " · open"));
        if (e.hypothesis != null) r.meta.add("Hypothesis: " + e.hypothesis);
        r.meta.add("Each plot is a planting batch; harvests and observations are the farm's own records. "
                + "Means are ± sample standard deviation over the plots that have the value; no significance test is made");
        for (String caution : ResearchRules.cautions(e)) r.meta.add("Caution: " + caution);
        if (e.conclusion != null) r.meta.add("Conclusion: " + e.conclusion);

        Report.Table sum = r.table("Summary by treatment", "Treatment", "Control", "Plots", "Marketable kg per plant",
                "± SD", "Difference from control %", "Days to first harvest", "Rejected share %", "Latest height cm",
                "Latest health 1–5");
        Experiment.Treatment control = ResearchRules.control(e);
        double controlKg = control == null ? Double.NaN
                : ResearchRules.summarize(control.plots, Experiment.Plot::kgPerPlant).mean;
        for (Experiment.Treatment t : e.treatments) {
            ResearchRules.Summary kg = ResearchRules.summarize(t.plots, Experiment.Plot::kgPerPlant);
            sum.row(t.name, t.control ? "yes" : null, t.plots.size(), num(kg.mean, 3), num(kg.sd, 3),
                    t.control ? null : num(ResearchRules.differencePct(kg.mean, controlKg), 1),
                    mean(t, Experiment.Plot::daysToFirstHarvest, 0), pct(mean(t, Experiment.Plot::rejectedShare)),
                    mean(t, p -> p.heightCm, 1), mean(t, p -> p.health, 1));
        }
        sum.emptyText = "No treatments yet.";

        Report.Table plots = r.table("Plots", "Treatment", "Batch", "Crop", "Location", "Planted", "Plants",
                "Harvests", "Marketable kg", "Rejected kg", "Marketable kg per plant", "First harvest", "Latest observation",
                "Height cm", "Leaves", "Health 1–5");
        for (Experiment.Treatment t : e.treatments) {
            for (Experiment.Plot p : t.plots) {
                plots.row(t.name, p.batchId, p.crop, p.location, iso(p.plantingDay), p.plants, p.harvests,
                        num(p.harvestKg, 2), num(p.rejectedKg, 2), num(p.kgPerPlant(), 3),
                        p.firstHarvestDay < 0 ? null : iso(p.firstHarvestDay),
                        p.lastObservationDay < 0 ? null : iso(p.lastObservationDay),
                        num(p.heightCm, 1), num(p.leaves, 0), num(p.health, 0));
            }
        }
        plots.emptyText = "No plots yet.";

        Report.Table treat = r.table("Treatments", "Treatment", "Control", "Description");
        for (Experiment.Treatment t : e.treatments) treat.row(t.name, t.control ? "yes" : null, t.description);
        treat.emptyText = "No treatments yet.";
        return r;
    }

    private static Object mean(Experiment.Treatment t, ToDoubleFunction<Experiment.Plot> f, int decimals) {
        return num(ResearchRules.summarize(t.plots, f).mean, decimals);
    }

    private static double mean(Experiment.Treatment t, ToDoubleFunction<Experiment.Plot> f) {
        return ResearchRules.summarize(t.plots, f).mean;
    }

    private static Object pct(double share) {
        return Double.isNaN(share) ? null : num(share * 100, 1);
    }

    /** A rounded number, or null (an empty cell) when not recorded. */
    static Object num(double v, int decimals) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return null;
        double f = Math.pow(10, decimals);
        return Math.round(v * f) / f;
    }

    static String iso(long epochDay) {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(epochDay * 86_400_000L));
    }
}
