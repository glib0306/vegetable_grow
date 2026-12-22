package com.vgi.domain;

import com.vgi.domain.models.HydroSystem;
import com.vgi.domain.models.ReservoirEvent;
import com.vgi.domain.usecases.EnvRules;
import com.vgi.domain.usecases.HydroRules;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HydroTest {
    private static final long TODAY = 20000;

    private static HydroSystem system(HydroSystem.Type type, double litres) {
        HydroSystem s = new HydroSystem();
        s.locationId = 1;
        s.name = "Rack";
        s.type = type;
        s.reservoirLitres = litres;
        return s;
    }

    private static ReservoirEvent event(ReservoirEvent.Kind kind, long day, double litres) {
        ReservoirEvent e = new ReservoirEvent();
        e.kind = kind;
        e.day = day;
        e.litres = litres;
        return e;
    }

    @Test
    public void systemValidation() {
        assertNull(HydroRules.validate(system(HydroSystem.Type.NFT, 40)));
        assertNotNull(HydroRules.validate(system(HydroSystem.Type.NFT, 0.2)));
        HydroSystem unnamed = system(HydroSystem.Type.NFT, 40);
        unnamed.name = " ";
        assertNotNull(HydroRules.validate(unnamed));
        // Aeroponic systems need a misting cycle; others ignore it.
        HydroSystem aero = system(HydroSystem.Type.AEROPONIC, 20);
        assertNotNull(HydroRules.validate(aero));
        aero.mistOnSec = 5;
        aero.mistOffSec = 120;
        assertNull(HydroRules.validate(aero));
        assertNull(HydroRules.mistingRemark(aero));
        aero.mistOffSec = 600;
        assertNotNull(HydroRules.mistingRemark(aero));
    }

    @Test
    public void eventValidation() {
        HydroSystem s = system(HydroSystem.Type.DWC, 40);
        assertNull(HydroRules.validate(event(ReservoirEvent.Kind.CHANGE, TODAY, 40), s, TODAY));
        assertNotNull(HydroRules.validate(event(ReservoirEvent.Kind.CHANGE, TODAY, Double.NaN), s, TODAY));
        assertNotNull(HydroRules.validate(event(ReservoirEvent.Kind.CHANGE, TODAY, 400), s, TODAY)); // 10× the reservoir
        assertNotNull(HydroRules.validate(event(ReservoirEvent.Kind.TOP_UP, TODAY + 1, 5), s, TODAY));
        assertNull(HydroRules.validate(event(ReservoirEvent.Kind.ADJUST, TODAY, Double.NaN), s, TODAY));
        ReservoirEvent ph = event(ReservoirEvent.Kind.ADJUST, TODAY, Double.NaN);
        ph.phAfter = 15;
        assertNotNull(HydroRules.validate(ph, s, TODAY));
        ReservoirEvent roots = event(ReservoirEvent.Kind.ROOT_CHECK, TODAY, Double.NaN);
        assertNotNull(HydroRules.validate(roots, s, TODAY));
        roots.roots = 5;
        assertNull(HydroRules.validate(roots, s, TODAY));
    }

    @Test
    public void solutionStatus() {
        HydroSystem s = system(HydroSystem.Type.DWC, 40);
        assertEquals(EnvRules.Level.INFO, HydroRules.status(s, Collections.<ReservoirEvent>emptyList(), TODAY).level);

        HydroRules.Status fresh = HydroRules.status(s, Arrays.asList(
                event(ReservoirEvent.Kind.TOP_UP, TODAY, 5), event(ReservoirEvent.Kind.CHANGE, TODAY - 3, 40)), TODAY);
        assertEquals(EnvRules.Level.GOOD, fresh.level);
        assertEquals(TODAY - 3, (long) fresh.lastChange);
        assertEquals(5, fresh.toppedUpSince, 1e-9);

        // Older than two weeks.
        assertEquals(EnvRules.Level.CAUTION, HydroRules.status(s, Collections.singletonList(
                event(ReservoirEvent.Kind.CHANGE, TODAY - 15, 40)), TODAY).level);

        // Top-ups since the change add up to more than the reservoir; top-ups before the change do not count.
        HydroRules.Status topped = HydroRules.status(s, Arrays.asList(
                event(ReservoirEvent.Kind.TOP_UP, TODAY, 25), event(ReservoirEvent.Kind.TOP_UP, TODAY - 1, 20),
                event(ReservoirEvent.Kind.CHANGE, TODAY - 5, 40), event(ReservoirEvent.Kind.TOP_UP, TODAY - 6, 100)), TODAY);
        assertEquals(EnvRules.Level.CAUTION, topped.level);
        assertEquals(45, topped.toppedUpSince, 1e-9);
        assertTrue(topped.message.contains("45 L"));
    }
}
