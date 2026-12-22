package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.learning.VirtualFarm;
import com.vgi.domain.learning.VirtualFarm.Action;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.VegetableSpecies;

import org.junit.Test;

public class VirtualFarmTest {

    private static VegetableSpecies lettuce() {
        VegetableSpecies s = new VegetableSpecies();
        s.commonName = "Lettuce";
        s.tempMinC = 4; s.tempOptLowC = 15; s.tempOptHighC = 20; s.tempMaxC = 27; s.baseTempC = 4;
        s.daysToMaturityMin = 45; s.daysToMaturityMax = 65;
        s.cropCoefficientMid = 1.0;
        s.yieldKgPerM2Min = 2; s.yieldKgPerM2Max = 4;
        return s;
    }

    private static VirtualFarm.Setup setup(long seed) {
        VirtualFarm.Setup u = new VirtualFarm.Setup();
        u.crop = lettuce();
        u.environment = EnvironmentType.OUTDOOR_FARM;
        u.areaM2 = 10;
        u.meanTempC = 17;
        u.seed = seed;
        u.pricePerKg = 2;
        return u;
    }

    /** Plays a careful season and returns the action codes used. */
    private static String playWell(VirtualFarm f) {
        StringBuilder log = new StringBuilder();
        while (f.status == VirtualFarm.Status.GROWING && f.day < 200) {
            if (f.water < 45) act(f, Action.WATER, log);
            if (f.nitrogen < 40) act(f, Action.FERTILIZE, log);
            if (f.day % 4 == 0) act(f, Action.SCOUT, log);
            if (f.scoutedPests > 35 && f.lastScoutDay == f.day) act(f, Action.BIOCONTROL, log);
            if (f.fraction() >= 1 && f.apply(Action.HARVEST) == null) { log.append("H "); break; }
            act(f, Action.NEXT_DAY, log);
        }
        return log.toString();
    }

    private static void act(VirtualFarm f, Action a, StringBuilder log) {
        if (f.apply(a) == null) log.append(a.code).append(' ');
    }

    @Test(timeout = 20000)
    public void carefulPlayHarvestsAndScoresWell() {
        VirtualFarm f = new VirtualFarm(setup(42));
        String actions = playWell(f);
        assertEquals(VirtualFarm.Status.HARVESTED, f.status);
        assertTrue("days " + f.day, f.day > 40 && f.day < 90);
        VirtualFarm.Score s = f.score();
        assertTrue("score " + s.total + " health " + f.health, s.total >= 70);
        assertTrue(f.harvestKg > 20);

        // The same setup and actions replay to the same game.
        VirtualFarm again = VirtualFarm.replay(setup(42), actions);
        assertEquals(f.day, again.day);
        assertEquals(f.harvestKg, again.harvestKg, 1e-9);
        assertEquals(s.total, again.score().total);
        assertEquals(f.log, again.log);
    }

    @Test(timeout = 20000)
    public void neglectFails() {
        VirtualFarm f = new VirtualFarm(setup(7));
        while (f.status == VirtualFarm.Status.GROWING) f.apply(Action.NEXT_DAY);
        assertEquals(VirtualFarm.Status.FAILED, f.status);
        assertEquals(0, f.score().yield);
    }

    @Test(timeout = 20000)
    public void harvestRules() {
        VirtualFarm f = new VirtualFarm(setup(3));
        assertNotNull(f.apply(Action.HARVEST));            // not ready
        assertEquals(VirtualFarm.Status.GROWING, f.status);
        // Overwatering moist soil waterlogs; feeding on top of high nitrogen burns roots.
        f.apply(Action.WATER);
        assertTrue(f.log.get(f.log.size() - 2).contains("still moist") || f.saturatedDays == 0);
        double before = f.health;
        f.apply(Action.FERTILIZE);                          // nitrogen 60 → 100, fine
        f.apply(Action.FERTILIZE);                          // nitrogen already 100 → burn
        assertEquals(before - 5, f.health, 1e-9);
        // Spraying blocks harvest for the pre-harvest interval and costs IPM points.
        while (f.fraction() < 1 && f.status == VirtualFarm.Status.GROWING) {
            if (f.water < 50) f.apply(Action.WATER);
            if (f.nitrogen < 40) f.apply(Action.FERTILIZE);
            if (f.pests > 30) f.apply(Action.BIOCONTROL);
            f.apply(Action.NEXT_DAY);
        }
        assertEquals(VirtualFarm.Status.GROWING, f.status);
        f.apply(Action.SPRAY);
        assertNotNull(f.apply(Action.HARVEST));
        for (int i = 0; i < VirtualFarm.PRE_HARVEST_DAYS; i++) f.apply(Action.NEXT_DAY);
        assertNull(f.apply(Action.HARVEST));
        assertTrue(f.score().ipm <= 7);
        assertNotNull(f.apply(Action.WATER));               // game over
    }
}
