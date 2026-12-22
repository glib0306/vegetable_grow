package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.Experiment;
import com.vgi.domain.report.Report;
import com.vgi.domain.report.ResearchReport;
import com.vgi.domain.usecases.ResearchRules;

import org.junit.Test;

import java.util.Arrays;

public class ResearchTest {

    private static Experiment.Plot plot(long batch, String crop, int plants, double kg, int harvests) {
        Experiment.Plot p = new Experiment.Plot();
        p.batchId = batch;
        p.crop = crop;
        p.location = "Field";
        p.plantingDay = 20000;
        p.plants = plants;
        p.harvestKg = kg;
        p.harvests = harvests;
        if (harvests > 0) p.firstHarvestDay = 20060;
        return p;
    }

    private static Experiment.Treatment treatment(String name, boolean control, Experiment.Plot... plots) {
        Experiment.Treatment t = new Experiment.Treatment();
        t.name = name;
        t.control = control;
        t.plots.addAll(Arrays.asList(plots));
        return t;
    }

    @Test
    public void statistics() {
        ResearchRules.Summary s = ResearchRules.summarize(Arrays.asList(plot(1, "Lettuce", 10, 2, 1),
                plot(2, "Lettuce", 10, 4, 1), plot(3, "Lettuce", 10, 0, 0)), Experiment.Plot::kgPerPlant);
        assertEquals(2, s.n);                      // the plot without a harvest is left out
        assertEquals(0.3, s.mean, 1e-9);
        assertEquals(Math.sqrt(0.02), s.sd, 1e-9); // sample SD of 0.2 and 0.4
        assertEquals(25, ResearchRules.differencePct(1.25, 1.0), 1e-9);
        assertTrue(Double.isNaN(ResearchRules.differencePct(1, 0)));
    }

    @Test
    public void validationAndCautions() {
        Experiment e = new Experiment();
        assertNotNull(ResearchRules.validate(e));
        e.title = "Two lettuces";
        e.factor = Experiment.Factor.FERTILIZER;
        assertNull(ResearchRules.validate(e));
        e.treatments.add(treatment("A", true, plot(1, "Lettuce", 10, 3, 1)));
        assertNotNull(ResearchRules.validateTreatment("a", e.treatments, false));   // same name
        assertNotNull(ResearchRules.validateTreatment("B", e.treatments, true));    // second control
        assertNull(ResearchRules.validateTreatment("B", e.treatments, false));
        assertNotNull(ResearchRules.validatePlot(e, 1));                            // batch already used
        assertNull(ResearchRules.validatePlot(e, 2));
        e.treatments.add(treatment("B", false, plot(2, "Spinach", 10, 4, 1)));
        String all = String.join(" ", ResearchRules.cautions(e));
        assertTrue(all, all.contains("fewer than 3 plots"));
        assertTrue(all, all.contains("different crops"));
    }

    @Test
    public void reportHasOneSummaryRowPerTreatment() {
        Experiment e = new Experiment();
        e.title = "Varieties";
        e.factor = Experiment.Factor.CULTIVAR;
        e.startDay = 20000;
        e.treatments.add(treatment("A", true, plot(1, "Lettuce", 10, 2, 1), plot(2, "Lettuce", 10, 2, 1)));
        e.treatments.add(treatment("B", false, plot(3, "Lettuce", 10, 3, 1)));
        Report r = ResearchReport.build(e, 20100);
        Report.Table sum = r.tables.get(0);
        assertEquals(2, sum.rows.size());
        assertEquals(0.2, (Double) sum.rows.get(0)[3], 1e-9);
        assertEquals(50.0, (Double) sum.rows.get(1)[5], 1e-9);     // 0.3 vs 0.2 kg per plant
        assertEquals(3, r.tables.get(1).rows.size());               // every plot listed
    }
}
