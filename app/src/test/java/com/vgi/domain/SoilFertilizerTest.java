package com.vgi.domain;

import com.vgi.domain.models.GrowingMedium;
import com.vgi.domain.models.SoilOverview;
import com.vgi.domain.models.SoilTest;
import com.vgi.domain.models.SoilTexture;
import com.vgi.domain.usecases.FertilizerRules;
import com.vgi.domain.usecases.SoilRules;

import org.junit.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SoilFertilizerTest {
    private static final long TODAY = 20_807;

    @Test public void usdaTextureClasses() {
        // Points well inside each region of the USDA texture triangle (sand, silt, clay).
        assertEquals(SoilTexture.SAND, SoilRules.classify(92, 5, 3));
        assertEquals(SoilTexture.LOAMY_SAND, SoilRules.classify(82, 12, 6));
        assertEquals(SoilTexture.SANDY_LOAM, SoilRules.classify(65, 25, 10));
        assertEquals(SoilTexture.LOAM, SoilRules.classify(40, 40, 20));
        assertEquals(SoilTexture.SILT_LOAM, SoilRules.classify(20, 65, 15));
        assertEquals(SoilTexture.SILT, SoilRules.classify(7, 88, 5));
        assertEquals(SoilTexture.SANDY_CLAY_LOAM, SoilRules.classify(60, 13, 27));
        assertEquals(SoilTexture.CLAY_LOAM, SoilRules.classify(33, 34, 33));
        assertEquals(SoilTexture.SILTY_CLAY_LOAM, SoilRules.classify(10, 57, 33));
        assertEquals(SoilTexture.SANDY_CLAY, SoilRules.classify(52, 6, 42));
        assertEquals(SoilTexture.SILTY_CLAY, SoilRules.classify(6, 47, 47));
        assertEquals(SoilTexture.CLAY, SoilRules.classify(20, 20, 60));
    }

    @Test public void textureBoundariesFollowTheTriangle() {
        assertEquals(SoilTexture.LOAM, SoilRules.classify(52, 28, 20));       // sand ≤ 52 is loam
        assertEquals(SoilTexture.SANDY_LOAM, SoilRules.classify(53, 28, 19)); // sand > 52, clay < 20
        assertEquals(SoilTexture.SILT, SoilRules.classify(10, 80, 10));       // silt ≥ 80, clay < 12
        assertEquals(SoilTexture.CLAY, SoilRules.classify(45, 15, 40));       // sand 45 is not > 45
        // Values that do not add up to 100 are scaled first: 20/20/10 is 40/40/20.
        assertEquals(SoilTexture.LOAM, SoilRules.classify(20, 20, 10));
    }

    @Test public void everyPointOfTheTriangleHasAClass() {
        for (double clay = 0; clay <= 100; clay += 0.5) {
            for (double silt = 0; silt <= 100 - clay; silt += 0.5) {
                assertNotNull(clay + "/" + silt, SoilRules.classify(100 - clay - silt, silt, clay));
            }
        }
    }

    private static SoilTest test() {
        SoilTest t = new SoilTest();
        t.day = TODAY;
        t.medium = GrowingMedium.SOIL;
        return t;
    }

    @Test public void soilTestValidation() {
        SoilTest t = test();
        assertEquals("Enter at least one measurement or observation.", SoilRules.validate(t, TODAY));
        t.ph = 6.5;
        assertNull(SoilRules.validate(t, TODAY));
        t.day = TODAY + 1;
        assertEquals("The test date cannot be in the future.", SoilRules.validate(t, TODAY));
        t.day = TODAY;
        t.ph = 14;
        assertEquals("pH must be between 2 and 11.", SoilRules.validate(t, TODAY));
        t.ph = 6.5;
        t.sandPct = 40;
        t.siltPct = 40;
        assertEquals("Enter sand, silt and clay together, or leave all three empty.", SoilRules.validate(t, TODAY));
        t.clayPct = 15;
        assertEquals("Sand, silt and clay must add up to 100 % (now 95 %).", SoilRules.validate(t, TODAY));
        t.clayPct = 20;
        assertNull(SoilRules.validate(t, TODAY));
        t.medium = GrowingMedium.COCO_COIR;
        assertEquals("Sand, silt and clay percentages apply to soil only.", SoilRules.validate(t, TODAY));
        t.sandPct = t.siltPct = t.clayPct = Double.NaN;
        t.ec = -1;
        assertEquals("EC must be between 0 and 50 dS/m.", SoilRules.validate(t, TODAY));
    }

    private static SoilOverview.Crop crop(String name, double min, double max) {
        SoilOverview.Crop c = new SoilOverview.Crop();
        c.name = name;
        c.phMin = min;
        c.phMax = max;
        return c;
    }

    @Test public void phIsComparedWithTheCropsGrowingThere() {
        SoilTest t = test();
        t.ph = 5.4;
        List<SoilRules.Finding> f = SoilRules.assess(t, java.util.Arrays.asList(
                crop("Tomato", 6.0, 6.8), crop("Potato", 5.0, 6.5)));
        assertEquals(1, f.size());
        assertEquals(SoilRules.Level.WARN, f.get(0).level);
        assertTrue(f.get(0).title, f.get(0).title.contains("Strongly acid"));
        assertTrue(f.get(0).title, f.get(0).title.contains("too acidic for Tomato (6–6.8)"));
        assertTrue(f.get(0).text.contains("lime"));

        t.ph = 6.2;
        f = SoilRules.assess(t, Collections.singletonList(crop("Tomato", 6.0, 6.8)));
        assertEquals(SoilRules.Level.GOOD, f.get(0).level);
    }

    @Test public void salinityOrganicMatterAndDrainage() {
        SoilTest t = test();
        t.ec = 5;
        t.organicMatterPct = 1.5;
        t.drainage = "POOR";
        List<SoilRules.Finding> f = SoilRules.assess(t, Collections.<SoilOverview.Crop>emptyList());
        assertEquals("EC 5 dS/m · Slightly saline", f.get(0).title);
        assertEquals(SoilRules.Level.WARN, f.get(0).level);
        assertEquals(SoilRules.Level.WARN, f.get(1).level);
        assertEquals("Waterlogging", f.get(2).title);
        assertEquals("Non-saline", SoilRules.salinityClass(1.9));
        assertEquals("Neutral", SoilRules.phClass(7.0));
        assertEquals("Very strongly acid", SoilRules.phClass(4.8));
    }

    @Test public void fertilizerProductAndApplicationRules() {
        assertEquals("Enter a product name.", FertilizerRules.product(" ", 10, 10, 10, Double.NaN));
        assertEquals("N, P2O5 and K2O together cannot be more than 100 %.", FertilizerRules.product("X", 46, 46, 10, 0));
        assertNull(FertilizerRules.product("Urea", 46, 0, 0, 25));
        assertEquals("Only 2 kg of this product is in stock. Add stock or lower the amount.",
                FertilizerRules.application(3, TODAY, TODAY, false, 2));
        assertNull(FertilizerRules.application(3, TODAY, TODAY, false, Double.NaN)); // stock not tracked
        assertNull(FertilizerRules.application(3, TODAY + 7, TODAY, true, 0));        // plans take no stock
        assertEquals("A planned application needs today or a later date.",
                FertilizerRules.application(3, TODAY - 1, TODAY, true, 10));
        assertEquals("A date in the future can only be planned. Choose Plan instead.",
                FertilizerRules.application(3, TODAY + 1, TODAY, false, 10));
    }

    @Test public void nutrientArithmetic() {
        // 2 kg of 10-10-10 supplies 200 g each of N, P2O5 and K2O.
        assertEquals(200, FertilizerRules.nutrientGrams(2, 10), 1e-9);
        // 10 g N per m² on 4 m² from urea (46 % N) needs 40 / 0.46 g = 0.087 kg.
        assertEquals(0.08696, FertilizerRules.productKgFor(10, 4, 46), 1e-5);
        assertTrue(Double.isNaN(FertilizerRules.productKgFor(10, 4, 0)));
        assertEquals(43.64, 100 * FertilizerRules.P_PER_P2O5, 1e-9);
    }
}
