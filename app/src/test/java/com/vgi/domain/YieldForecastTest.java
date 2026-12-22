package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.YieldEstimate;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class YieldForecastTest {

    private static VegetableSpecies broccoli() {
        VegetableSpecies s = new VegetableSpecies();
        s.inRowSpacingCm = 50; s.rowSpacingCm = 50;          // 4 plants per m²
        s.yieldKgPerM2Min = 1; s.yieldKgPerM2Max = 2;
        s.tempMinC = 4; s.tempOptLowC = 15; s.tempOptHighC = 20; s.tempMaxC = 27;
        return s;
    }

    @Test
    public void noRecordsKeepsTheDatasetEstimate() {
        YieldEstimate.Forecast f = YieldEstimate.forecast(8, broccoli(), 10, -1, Collections.emptyList(), Collections.emptyList());
        assertEquals(2, f.dataset[0], 1e-9);                   // 8 plants = 2 m² × 1 kg
        assertEquals(4, f.dataset[1], 1e-9);
        assertTrue(f.factors.isEmpty());
        assertEquals(2, f.adjusted[0], 1e-9);
        assertNull(f.combined);
    }

    @Test
    public void crowdingHealthAndTemperatureReduceIt() {
        // 40 plants need 10 m² but the location has 5 m²; health 3 of 5; 2 of 4 temperatures outside the optimum.
        YieldEstimate.Forecast f = YieldEstimate.forecast(40, broccoli(), 5, 3,
                Arrays.asList(16.0, 18.0, 23.0, 24.0), Collections.emptyList());
        assertEquals(3, f.factors.size());
        double m = 0.5 * 0.75 * (1 - 0.25 * 2 / 4.0);
        assertEquals(10 * m, f.adjusted[0], 1e-9);
        assertEquals(20 * m, f.adjusted[1], 1e-9);
    }

    @Test
    public void historyIsBlendedFromTwoBatches() {
        YieldEstimate.Forecast one = YieldEstimate.forecast(8, broccoli(), 10, -1, null, Collections.singletonList(0.4));
        assertEquals(1, one.historyBatches);
        assertNull(one.combined);
        YieldEstimate.Forecast two = YieldEstimate.forecast(8, broccoli(), 10, -1, null, Arrays.asList(0.4, 0.6));
        assertEquals(0.5, two.historyKgPerPlant, 1e-9);
        assertEquals((2 + 4) / 2.0, two.combined[0], 1e-9);    // history: 8 × 0.5 = 4 kg
        assertEquals((4 + 4) / 2.0, two.combined[1], 1e-9);
    }
}
