package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.GrowingUnit;
import com.vgi.domain.models.SiteOverview;
import com.vgi.domain.models.SiteProfile;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.SiteRules;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SiteTest {

    private static SiteOverview.Planting planting(String family, long day) {
        SiteOverview.Planting p = new SiteOverview.Planting();
        p.family = family;
        p.plantingDay = day;
        return p;
    }

    @Test
    public void rotationWarnsOnlyForRecentSameFamilyInSoil() {
        long today = 20000;
        List<SiteOverview.Planting> h = Arrays.asList(planting("Brassicaceae", today - 200), planting("Solanaceae", today - 1200));
        assertNotNull(SiteRules.rotationWarning(EnvironmentType.OUTDOOR_FARM, h, "Brassicaceae", today));
        assertNull(SiteRules.rotationWarning(EnvironmentType.OUTDOOR_FARM, h, "Solanaceae", today));   // over 3 years ago
        assertNull(SiteRules.rotationWarning(EnvironmentType.OUTDOOR_FARM, h, "Fabaceae", today));
        assertNull(SiteRules.rotationWarning(EnvironmentType.CONTAINER_GARDEN, h, "Brassicaceae", today));
        assertNull(SiteRules.rotationWarning(EnvironmentType.HYDROPONICS, h, "Brassicaceae", today));
        assertTrue(SiteRules.rotationWarning(EnvironmentType.GREENHOUSE, h, "Brassicaceae", today).contains("about 29 months"));
        assertEquals(1, SiteRules.recentFamilies(h, today).size());
    }

    @Test
    public void unitsAndTotals() {
        GrowingUnit rack = new GrowingUnit();
        rack.kind = GrowingUnit.Kind.RACK;
        rack.name = "Rack 1";
        rack.lengthM = 1.2; rack.widthM = 0.5; rack.levels = 4;
        assertNull(SiteRules.validate(rack));
        assertEquals(0.6, rack.footprintM2(), 1e-9);
        assertEquals(2.4, rack.growingAreaM2(), 1e-9);

        GrowingUnit pots = new GrowingUnit();
        pots.kind = GrowingUnit.Kind.CONTAINER;
        pots.name = "Pots";
        pots.volumeL = 20; pots.quantity = 6;
        assertNull(SiteRules.validate(pots));
        assertEquals(120, pots.totalVolumeL(), 1e-9);
        assertTrue(Double.isNaN(pots.footprintM2()));

        List<GrowingUnit> all = Arrays.asList(rack, pots);
        assertEquals(0.6, SiteRules.footprint(all), 1e-9);
        assertEquals(2.4, SiteRules.growingArea(all), 1e-9);
        assertEquals(120, SiteRules.containerVolume(all), 1e-9);

        GrowingUnit bad = new GrowingUnit();
        bad.kind = GrowingUnit.Kind.BED;
        bad.name = "Bed";
        assertNotNull(SiteRules.validate(bad));            // a bed needs its size
        bad.lengthM = 2;
        assertNotNull(SiteRules.validate(bad));            // width missing
        bad.widthM = 1;
        assertNull(SiteRules.validate(bad));
        bad.name = " ";
        assertNotNull(SiteRules.validate(bad));
        pots.volumeL = Double.NaN;
        assertNotNull(SiteRules.validate(pots));           // containers need a volume or a size
    }

    @Test
    public void profileFigures() {
        SiteProfile p = new SiteProfile();
        assertNull(SiteRules.validate(p));                 // everything optional
        assertTrue(Double.isNaN(SiteRules.kwhPerDay(p)));
        p.lightWatts = 300; p.lightHours = 16;
        assertEquals(4.8, SiteRules.kwhPerDay(p), 1e-9);
        p.sunHours = 25;
        assertNotNull(SiteRules.validate(p));
        p.sunHours = 5;
        assertNull(SiteRules.validate(p));

        VegetableSpecies lettuce = new VegetableSpecies(), tomato = new VegetableSpecies();
        lettuce.commonName = "Lettuce"; lettuce.minLightHours = 4;
        tomato.commonName = "Tomato"; tomato.minLightHours = 8;
        List<VegetableSpecies> fit = SiteRules.fitsSun(Arrays.asList(lettuce, tomato), 5);
        assertEquals(Collections.singletonList(lettuce), fit);
        assertTrue(SiteRules.fitsSun(Arrays.asList(lettuce, tomato), Double.NaN).isEmpty());
        assertFalse(SiteRules.rotationApplies(EnvironmentType.VERTICAL_FARM));
    }
}
