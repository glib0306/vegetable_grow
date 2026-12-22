package com.vgi.domain;

import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.GrowingConditions;
import com.vgi.domain.models.SuitabilityResult;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.GrowthSimulator;
import com.vgi.domain.usecases.SuitabilityEngine;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class IntelligenceTest {

    @Test public void idealConditionsAreSuitable() {
        GrowingConditions c = new GrowingConditions();
        c.avgTempC = 24; c.minTempC = 16; c.maxTempC = 30; c.lightHours = 10; c.ph = 6.5;
        SuitabilityResult r = SuitabilityEngine.evaluate(TestData.tomato(), c);
        assertEquals(100, r.score);
        assertEquals(SuitabilityResult.Rating.SUITABLE, r.getRating());
        assertTrue(r.warnings.isEmpty());
    }

    @Test public void unknownConditionsAreNotPenalised() {
        SuitabilityResult r = SuitabilityEngine.evaluate(TestData.tomato(), new GrowingConditions());
        assertEquals(100, r.score);
    }

    @Test public void shadyBalconyFavoursLettuceOverTomato() {
        GrowingConditions c = new GrowingConditions();
        c.environment = EnvironmentType.APARTMENT_BALCONY;
        c.avgTempC = 18; c.minTempC = 10; c.maxTempC = 24; c.lightHours = 4.5; c.containerLitres = 10;
        List<SuitabilityResult> ranked = SuitabilityEngine.rank(Arrays.asList(TestData.tomato(), TestData.lettuce()), c);
        assertEquals("Lettuce", ranked.get(0).species.commonName);
        SuitabilityResult tomato = ranked.get(1);
        assertFalse(tomato.getRating() == SuitabilityResult.Rating.SUITABLE);
        assertFalse(tomato.recommendations.isEmpty());
    }

    @Test public void tinyContainerBlocksLargeCrop() {
        GrowingConditions c = new GrowingConditions();
        c.environment = EnvironmentType.CONTAINER_GARDEN;
        c.containerLitres = 10;
        SuitabilityResult r = SuitabilityEngine.evaluate(TestData.pumpkin(), c);
        assertTrue(r.blocking);
        assertEquals(SuitabilityResult.Rating.UNSUITABLE, r.getRating());
    }

    @Test public void hydroponicsRejectsUnsuitableCrop() {
        GrowingConditions c = new GrowingConditions();
        c.environment = EnvironmentType.HYDROPONICS;
        assertEquals(SuitabilityResult.Rating.UNSUITABLE, SuitabilityEngine.evaluate(TestData.pumpkin(), c).getRating());
        assertEquals(SuitabilityResult.Rating.SUITABLE, SuitabilityEngine.evaluate(TestData.lettuce(), c).getRating());
    }

    @Test public void simulationAtOptimumMatchesAverageDays() {
        VegetableSpecies t = TestData.tomato();
        // Optimum midpoint is 24°C; at that temperature the simulated time equals the average days (73).
        GrowthSimulator.Result r = GrowthSimulator.simulate(t, 24, 1, 5);
        assertEquals(t.averageDaysToMaturity(), r.daysToHarvest);
        assertEquals(6, r.stages.size());
        assertEquals(0, r.stages.get(0).startDay);
        assertEquals(4, r.yieldKgMin, 1e-9);
        assertEquals(10, r.yieldKgMax, 1e-9);
    }

    @Test public void coolerConditionsSlowDevelopment() {
        VegetableSpecies t = TestData.tomato();
        int warm = GrowthSimulator.simulate(t, 24, 1, 5).daysToHarvest;
        int cool = GrowthSimulator.simulate(t, 17, 1, 5).daysToHarvest;
        assertTrue(cool > warm);
    }

    @Test public void tooColdCannotMature() {
        GrowthSimulator.Result r = GrowthSimulator.simulate(TestData.tomato(), 8, 1, 5);
        assertEquals(-1, r.daysToHarvest);
        assertFalse(r.limitations.isEmpty());
    }
}
