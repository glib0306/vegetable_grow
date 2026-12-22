package com.vgi.domain;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.Companions;
import com.vgi.domain.usecases.SeasonPlanner;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SeasonPlannerTest {

    /** Seoul-like monthly means, °C. */
    private static final double[] TEMPERATE = {-2, 0, 6, 13, 18, 23, 25, 26, 21, 15, 7, 0};

    private static VegetableSpecies crop(String name, double min, double low, double high, double max, double base, int dMin, int dMax) {
        VegetableSpecies s = new VegetableSpecies();
        s.commonName = name;
        s.tempMinC = min; s.tempOptLowC = low; s.tempOptHighC = high; s.tempMaxC = max; s.baseTempC = base;
        s.daysToMaturityMin = dMin; s.daysToMaturityMax = dMax;
        return s;
    }

    private static final VegetableSpecies TOMATO = crop("Tomato", 10, 21, 27, 35, 10, 60, 85);
    private static final VegetableSpecies LETTUCE = crop("Lettuce", 4, 15, 20, 27, 4, 45, 75);

    @Test
    public void calendarConversionsRoundTrip() {
        for (long d = -1000; d < 30000; d += 37) {
            int[] c = SeasonPlanner.civil(d);
            assertEquals(d, SeasonPlanner.epochDay(c[0], c[1], c[2]));
        }
        assertArrayEquals(new int[]{2000, 2, 29}, SeasonPlanner.civil(11016));
        assertArrayEquals(new int[]{1970, 1, 1}, SeasonPlanner.civil(0));
    }

    @Test
    public void dailyTemperatureFollowsTheMonths() {
        long jul15 = SeasonPlanner.epochDay(2027, 7, 16);   // the middle of July
        assertEquals(25, SeasonPlanner.dailyTemp(TEMPERATE, jul15), 0.2);
        long aug1 = SeasonPlanner.epochDay(2027, 8, 1);     // halfway between July and August means
        assertEquals(25.5, SeasonPlanner.dailyTemp(TEMPERATE, aug1), 0.1);
        long jan1 = SeasonPlanner.epochDay(2027, 1, 1);     // between December (0) and January (-2)
        assertEquals(-1, SeasonPlanner.dailyTemp(TEMPERATE, jan1), 0.1);
    }

    @Test
    public void tomatoesFitSummerNotWinter() {
        List<SeasonPlanner.Run> cal = SeasonPlanner.calendar(TOMATO, TEMPERATE, SeasonPlanner.epochDay(2027, 1, 1));
        assertEquals(12, cal.size());
        assertEquals(SeasonPlanner.Outcome.COLD, cal.get(0).outcome);           // January
        assertEquals(SeasonPlanner.Outcome.GOOD, cal.get(4).outcome);           // May
        assertTrue(cal.get(4).days > 55 && cal.get(4).days < 110);
        assertFalse(cal.get(9).outcome == SeasonPlanner.Outcome.GOOD);         // October: autumn cold
        // A warm greenhouse all year suits every month.
        double[] greenhouse = {22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22};
        for (SeasonPlanner.Run r : SeasonPlanner.calendar(TOMATO, greenhouse, 20000)) assertEquals(SeasonPlanner.Outcome.GOOD, r.outcome);
    }

    @Test
    public void successionAndHeat() {
        List<SeasonPlanner.Run> s = SeasonPlanner.succession(LETTUCE, TEMPERATE, SeasonPlanner.epochDay(2027, 4, 1), 14, 6);
        assertEquals(6, s.size());
        assertEquals(14, s.get(1).sowDay - s.get(0).sowDay);
        assertTrue(s.get(0).harvestDay < s.get(5).harvestDay);
        double[] hot = {30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30};
        assertEquals(SeasonPlanner.Outcome.HEAT, SeasonPlanner.simulate(LETTUCE, hot, 20000).outcome);
        assertNotNull(SeasonPlanner.validateSuccession(1, 5));
        assertNotNull(SeasonPlanner.validateSuccession(14, 1));
        assertNull(SeasonPlanner.validateSuccession(14, 6));
        assertNotNull(SeasonPlanner.validateMonthly(new double[]{1, 2}));
        assertNull(SeasonPlanner.validateMonthly(TEMPERATE));
    }

    @Test
    public void companionPairsAreConsistent() {
        Set<String> crops = new HashSet<>(java.util.Arrays.asList("Basil", "Beetroot", "Bok choy", "Broccoli", "Bush bean", "Cabbage",
                "Carrot", "Cauliflower", "Celery", "Cherry tomato", "Chili pepper", "Cucumber", "Eggplant", "Garden pea", "Garlic",
                "Kale", "Lettuce", "Okra", "Onion", "Potato", "Pumpkin", "Radish", "Spinach", "Sweet corn", "Sweet pepper",
                "Sweet potato", "Swiss chard", "Tomato", "Watermelon", "Zucchini"));
        Set<String> seen = new HashSet<>();
        for (Companions.Pair p : Companions.PAIRS) {
            assertTrue(p.a, crops.contains(p.a));
            assertTrue(p.b, crops.contains(p.b));
            assertTrue("duplicate " + p.a + "/" + p.b, seen.add(p.a.compareTo(p.b) < 0 ? p.a + "|" + p.b : p.b + "|" + p.a));
            assertFalse(p.why.isEmpty());
        }
        List<Companions.Pair> tomato = Companions.forCrop("tomato");
        assertFalse(tomato.get(0).good);                                    // avoids come first
        assertEquals("Potato", tomato.get(0).other("Tomato"));
        assertEquals(Companions.Strength.EVIDENCE, Companions.between("Potato", "Tomato").strength);
        assertNull(Companions.between("Okra", "Kale"));
    }
}
