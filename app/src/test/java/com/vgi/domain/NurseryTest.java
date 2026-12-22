package com.vgi.domain;

import com.vgi.domain.models.SeedLot;
import com.vgi.domain.models.SeedlingCheck;
import com.vgi.domain.models.Sowing;
import com.vgi.domain.usecases.NurseryRules;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class NurseryTest {
    private static final long TODAY = 20000;

    private static SeedLot lot(long id, long species, int received, int left, double claimed) {
        SeedLot l = new SeedLot();
        l.id = id;
        l.speciesId = species;
        l.seedsReceived = received;
        l.seedsLeft = left;
        l.receivedDay = TODAY - 30;
        l.claimedGerminationPct = claimed;
        return l;
    }

    private static Sowing sowing(long species, Long lotId, int seeds, long sown, int germinated) {
        Sowing s = new Sowing();
        s.speciesId = species;
        s.seedLotId = lotId;
        s.seedsSown = seeds;
        s.sownDay = sown;
        s.plannedTransplantDay = sown + NurseryRules.DEFAULT_TRANSPLANT_DAYS;
        s.germinated = germinated;
        return s;
    }

    @Test
    public void seedLotValidation() {
        assertNull(NurseryRules.validate(lot(1, 5, 200, 200, 85), TODAY));
        assertNotNull(NurseryRules.validate(lot(1, 0, 200, 200, 85), TODAY));
        assertNotNull(NurseryRules.validate(lot(1, 5, 0, 0, 85), TODAY));
        assertNotNull(NurseryRules.validate(lot(1, 5, 200, 200, 120), TODAY));
        assertNull(NurseryRules.validate(lot(1, 5, 200, 200, Double.NaN), TODAY));
        SeedLot future = lot(1, 5, 200, 200, 85);
        future.receivedDay = TODAY + 1;
        assertNotNull(NurseryRules.validate(future, TODAY));
    }

    @Test
    public void sowingChecksStockCropAndDates() {
        SeedLot l = lot(7, 5, 200, 30, 85);
        assertNull(NurseryRules.validate(sowing(5, 7L, 30, TODAY, -1), l, TODAY));
        String err = NurseryRules.validate(sowing(5, 7L, 31, TODAY, -1), l, TODAY);
        assertTrue(err, err.contains("30 seeds are left"));
        assertNotNull(NurseryRules.validate(sowing(6, 7L, 10, TODAY, -1), l, TODAY)); // another crop
        assertTrue(NurseryRules.validate(sowing(5, 7L, 10, l.receivedDay - 1, -1), l, TODAY).contains("before this seed lot"));
        assertNotNull(NurseryRules.validate(sowing(5, null, 10, TODAY + 1, -1), null, TODAY));
        assertNotNull(NurseryRules.validate(sowing(5, null, 0, TODAY, -1), null, TODAY));
        Sowing late = sowing(5, null, 10, TODAY, -1);
        late.plannedTransplantDay = TODAY + NurseryRules.MAX_NURSERY_DAYS + 1;
        assertNotNull(NurseryRules.validate(late, null, TODAY));
        late.plannedTransplantDay = TODAY;
        assertNotNull(NurseryRules.validate(late, null, TODAY));
    }

    @Test
    public void checkAndTransplantLimits() {
        Sowing s = sowing(5, null, 50, TODAY - 10, -1);
        SeedlingCheck k = new SeedlingCheck();
        k.day = TODAY;
        k.germinated = 40;
        assertNull(NurseryRules.validate(k, s, TODAY));
        k.germinated = 51;
        assertNotNull(NurseryRules.validate(k, s, TODAY));
        k.germinated = 40;
        k.day = TODAY - 11;
        assertNotNull(NurseryRules.validate(k, s, TODAY)); // before sowing
        k.day = TODAY;
        k.heightCm = 150;
        assertNotNull(NurseryRules.validate(k, s, TODAY));

        // Before any check, up to the seeds sown; after one, up to the seedlings counted.
        assertNull(NurseryRules.validateTransplant(s, 50, TODAY, TODAY));
        s.germinated = 38;
        assertNull(NurseryRules.validateTransplant(s, 38, TODAY, TODAY));
        assertTrue(NurseryRules.validateTransplant(s, 39, TODAY, TODAY).contains("38"));
        assertNotNull(NurseryRules.validateTransplant(s, 10, TODAY + 1, TODAY));
        s.status = Sowing.Status.TRANSPLANTED;
        assertNotNull(NurseryRules.validateTransplant(s, 10, TODAY, TODAY));
    }

    @Test
    public void germinationFigures() {
        Sowing s = sowing(5, 7L, 50, TODAY - 10, 38);
        assertEquals(76, NurseryRules.germinationPct(s), 1e-9);
        assertTrue(Double.isNaN(NurseryRules.germinationPct(sowing(5, 7L, 50, TODAY, -1))));
        s.firstEmergenceDay = TODAY - 4;
        assertEquals(6, NurseryRules.daysToEmergence(s));

        // Lot germination is weighted by seeds sown and skips unchecked sowings and other lots.
        SeedLot l = lot(7, 5, 200, 50, 90);
        double g = NurseryRules.lotGermination(l, Arrays.asList(s, sowing(5, 7L, 100, TODAY, 70),
                sowing(5, 7L, 20, TODAY, -1), sowing(5, 8L, 100, TODAY, 0)));
        assertEquals(100.0 * 108 / 150, g, 1e-9);
        // 72 % against the packet's 90 %: more than 15 points below, so it is remarked on.
        assertNotNull(NurseryRules.lotRemark(l, g, TODAY));
        assertNull(NurseryRules.lotRemark(l, 80, TODAY));
        l.useByDay = TODAY - 1;
        assertTrue(NurseryRules.lotRemark(l, Double.NaN, TODAY).contains("use-by"));
    }

    @Test
    public void seedsNeededIncludesSpare() {
        // 40 plants at 80 %: 50 seeds, plus 10 % spare = 55.
        assertEquals(55, NurseryRules.seedsFor(40, 80));
        assertEquals(-1, NurseryRules.seedsFor(40, 0));
        assertEquals(-1, NurseryRules.seedsFor(0, 80));
        // 1 plant at 100 %: 1.1 seeds, rounded up to 2.
        assertEquals(2, NurseryRules.seedsFor(1, 100));
    }
}
