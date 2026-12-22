package com.vgi.domain;

import com.vgi.domain.models.GrowthObservation;
import com.vgi.domain.usecases.ObservationRules;
import com.vgi.domain.usecases.YieldEstimate;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** FR-017 growth observations and FR-028 batch yield estimate. */
public class GrowthMonitoringTest {
    private static final long TODAY = 20_000, PLANTED = 19_960;

    private static GrowthObservation obs() {
        GrowthObservation o = new GrowthObservation();
        o.epochDay = TODAY;
        o.stage = "VEGETATIVE";
        return o;
    }

    @Test public void stageOnlyObservationIsValid() {
        GrowthObservation o = obs();
        assertNull(ObservationRules.check(o, PLANTED, TODAY));
        assertFalse(o.hasMeasurement());
    }

    @Test public void dateMustBeBetweenPlantingAndToday() {
        GrowthObservation o = obs();
        o.epochDay = TODAY + 1;
        assertNotNull(ObservationRules.check(o, PLANTED, TODAY));
        o.epochDay = PLANTED - 1;
        assertNotNull(ObservationRules.check(o, PLANTED, TODAY));
        o.epochDay = PLANTED;
        assertNull(ObservationRules.check(o, PLANTED, TODAY));
    }

    @Test public void stageIsRequired() {
        GrowthObservation o = obs();
        o.stage = null;
        assertNotNull(ObservationRules.check(o, PLANTED, TODAY));
    }

    @Test public void implausibleMeasurementsAreRejected() {
        GrowthObservation o = obs();
        o.heightCm = 4500; // 45 m: an extra zero or wrong unit
        assertNotNull(ObservationRules.check(o, PLANTED, TODAY));
        o.heightCm = 45;
        o.stemDiameterMm = -1;
        assertNotNull(ObservationRules.check(o, PLANTED, TODAY));
        o.stemDiameterMm = 8;
        o.healthScore = 6;
        assertNotNull(ObservationRules.check(o, PLANTED, TODAY));
        o.healthScore = 4;
        assertNull(ObservationRules.check(o, PLANTED, TODAY));
        assertTrue(o.hasMeasurement());
    }

    @Test public void occupiedAreaFromSpacing() {
        // 45 x 90 cm -> 0.405 m2 per plant; 20 plants -> 8.1 m2
        assertEquals(8.1, YieldEstimate.occupiedAreaM2(20, 45, 90), 1e-9);
        assertEquals(0, YieldEstimate.occupiedAreaM2(20, 0, 90), 1e-9);
    }

    @Test public void yieldRangeScalesWithArea() {
        double[] r = YieldEstimate.rangeKg(20, 45, 90, 4, 10);
        assertEquals(32.4, r[0], 1e-9);
        assertEquals(81.0, r[1], 1e-9);
        assertNull(YieldEstimate.rangeKg(20, 45, 90, 0, 0));
    }

    @Test public void progressAgainstLowEstimate() {
        assertEquals(0.5, YieldEstimate.progressToLowEstimate(16.2, new double[]{32.4, 81}), 1e-9);
        assertTrue(Double.isNaN(YieldEstimate.progressToLowEstimate(5, null)));
    }
}
