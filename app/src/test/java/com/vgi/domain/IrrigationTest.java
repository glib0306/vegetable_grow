package com.vgi.domain;

import com.vgi.domain.models.IrrigationMethod;
import com.vgi.domain.models.IrrigationRecord;
import com.vgi.domain.models.IrrigationSchedule;
import com.vgi.domain.models.WaterOverview;
import com.vgi.domain.usecases.IrrigationRules;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class IrrigationTest {
    private static final long TODAY = 1000;

    private static WaterOverview.Crop crop(int plants, long planted, long harvest, double kcMid) {
        WaterOverview.Crop c = new WaterOverview.Crop();
        c.name = "Test";
        c.plants = plants;
        c.plantingDay = planted;
        c.harvestDay = harvest;
        c.kcMid = kcMid;
        c.inRowCm = 50;
        c.rowCm = 50;
        return c;
    }

    private static IrrigationRecord rec(long day, double litres, IrrigationMethod m) {
        IrrigationRecord r = new IrrigationRecord();
        r.day = day;
        r.litres = litres;
        r.method = m;
        return r;
    }

    @Test public void kcFollowsStage() {
        // 100-day crop: day 5 germination, day 30 vegetative, day 60 flowering, day 95 maturity.
        assertEquals(0.6, IrrigationRules.kc(1.05, 0, 100, 5), 1e-9);
        assertEquals(0.825, IrrigationRules.kc(1.05, 0, 100, 30), 1e-9);
        assertEquals(1.05, IrrigationRules.kc(1.05, 0, 100, 60), 1e-9);
        assertEquals(0.8925, IrrigationRules.kc(1.05, 0, 100, 95), 1e-9);
        assertEquals(0.5, IrrigationRules.kc(0.5, 0, 100, 5), 1e-9);   // never above Kc mid
    }

    @Test public void estimateUsesSpacingAndEt0() {
        // 8 plants at 50 × 50 cm = 2 m²; flowering, Kc 1.0; ET0 5 mm → 5 mm × 2 m² = 10 L/day.
        IrrigationRules.Estimate e = IrrigationRules.estimate(Collections.singletonList(crop(8, TODAY - 60, TODAY + 40, 1.0)), 5, 10, TODAY);
        assertEquals(2.0, e.crops.get(0).areaM2, 1e-9);
        assertEquals(10.0, e.litresPerDay, 1e-9);
        assertFalse(e.scaled);
    }

    @Test public void estimateScalesToLocationArea() {
        // 40 plants need 10 m² by spacing, the location has 4 m².
        IrrigationRules.Estimate e = IrrigationRules.estimate(Collections.singletonList(crop(40, TODAY - 60, TODAY + 40, 1.0)), 5, 4, TODAY);
        assertTrue(e.scaled);
        assertEquals(4.0, e.crops.get(0).areaM2, 1e-9);
        assertEquals(20.0, e.litresPerDay, 1e-9);
    }

    @Test public void noEt0NoEstimate() {
        assertTrue(IrrigationRules.estimate(Collections.singletonList(crop(8, 0, 100, 1)), Double.NaN, 10, 50).crops.isEmpty());
    }

    @Test public void effectiveWaterAndDailyTotals() {
        java.util.List<IrrigationRecord> recs = Arrays.asList(
                rec(TODAY, 10, IrrigationMethod.DRIP),          // 9 L at the roots
                rec(TODAY - 3, 20, IrrigationMethod.MANUAL),    // 12 L
                rec(TODAY - 7, 50, IrrigationMethod.DRIP));     // outside 7 days
        assertEquals(21.0, IrrigationRules.effectiveLitres(recs, TODAY, 7), 1e-9);
        assertArrayEquals(new double[]{0, 0, 0, 20, 0, 0, 10}, IrrigationRules.daily(recs, TODAY, 7), 1e-9);
        assertNotNull(IrrigationRules.adequacy(21, 70));
        assertTrue(IrrigationRules.adequacy(21, 70).startsWith("Less"));
        assertTrue(IrrigationRules.adequacy(70, 70).startsWith("Close"));
        assertTrue(IrrigationRules.adequacy(100, 70).startsWith("More"));
        assertNull(IrrigationRules.adequacy(10, 0));
    }

    @Test public void validation() {
        IrrigationRecord r = rec(TODAY, 5, IrrigationMethod.DRIP);
        assertNull(IrrigationRules.validate(r, TODAY));
        r.day = TODAY + 1;
        assertNotNull(IrrigationRules.validate(r, TODAY));
        r.day = TODAY;
        r.litres = 0;
        assertNotNull(IrrigationRules.validate(r, TODAY));
        r.litres = 5;
        r.moisturePct = 120;
        assertNotNull(IrrigationRules.validate(r, TODAY));

        IrrigationSchedule s = new IrrigationSchedule();
        s.intervalDays = 0;
        s.litres = 5;
        assertNotNull(IrrigationRules.validate(s));
        s.intervalDays = 3;
        assertNull(IrrigationRules.validate(s));
        assertNotNull(IrrigationRules.validateEt0(0));
        assertNull(IrrigationRules.validateEt0(4.5));
    }

    @Test public void scheduleDueDay() {
        IrrigationSchedule s = new IrrigationSchedule();
        s.startDay = 100;
        s.intervalDays = 3;
        assertEquals(100, s.dueDay());
        s.lastDoneDay = 104L;
        assertEquals(107, s.dueDay());
    }
}
