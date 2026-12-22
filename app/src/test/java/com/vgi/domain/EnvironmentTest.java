package com.vgi.domain;

import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvOverview;
import com.vgi.domain.models.EnvReading;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.usecases.EnvRules;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class EnvironmentTest {
    private static final long TODAY = 20000;

    private static EnvOverview.Crop crop(String name, double min, double optLow, double optHigh, double max,
                                         double dli, double phMin, double phMax) {
        EnvOverview.Crop c = new EnvOverview.Crop();
        c.name = name;
        c.tempMin = min;
        c.tempOptLow = optLow;
        c.tempOptHigh = optHigh;
        c.tempMax = max;
        c.dliMin = dli;
        c.phMin = phMin;
        c.phMax = phMax;
        return c;
    }

    private static EnvReading reading(EnvMetric m, double v, long day, int minute, long createdAt) {
        EnvReading r = new EnvReading(1, day, minute, m, v);
        r.createdAt = createdAt;
        return r;
    }

    private static final EnvOverview.Crop BROCCOLI = crop("Broccoli", 4, 15, 20, 30, 12, 6.0, 7.0);
    private static final EnvOverview.Crop TOMATO = crop("Tomato", 10, 18, 27, 35, 20, 5.8, 6.8);

    @Test
    public void validationChecksRangeDateAndTime() {
        assertNull(EnvRules.validate(new EnvReading(1, TODAY, 600, EnvMetric.AIR_TEMP, -5), TODAY));
        assertNotNull(EnvRules.validate(new EnvReading(1, TODAY, 600, EnvMetric.HUMIDITY, 101), TODAY));
        assertNotNull(EnvRules.validate(new EnvReading(1, TODAY, 600, EnvMetric.PH, 14.5), TODAY));
        assertNotNull(EnvRules.validate(new EnvReading(1, TODAY + 1, 600, EnvMetric.PH, 6), TODAY));
        assertNotNull(EnvRules.validate(new EnvReading(1, TODAY, 1440, EnvMetric.PH, 6), TODAY));
        assertNotNull(EnvRules.validate(new EnvReading(1, TODAY, 600, null, 6), TODAY));
        assertNotNull(EnvRules.validate(new EnvReading(1, TODAY, 600, EnvMetric.EC, Double.NaN), TODAY));
        assertNotNull(EnvRules.validate(Collections.<EnvReading>emptyList(), TODAY));
        assertTrue(EnvRules.validate(new EnvReading(1, TODAY, 600, EnvMetric.HUMIDITY, 101), TODAY).startsWith("Relative humidity"));
        assertNull(EnvRules.validateLightHours(16));
        assertNotNull(EnvRules.validateLightHours(25));
        assertNotNull(EnvRules.validateLightHours(0));
    }

    @Test
    public void dliAndVpdArithmetic() {
        // 400 µmol/m²/s for 16 h = 400 × 57 600 s / 10^6 = 23.04 mol/m²/day.
        assertEquals(23.04, EnvRules.dli(400, 16), 1e-9);
        // FAO-56: es(25 °C) = 3.168 kPa; at 60 % RH the deficit is 40 % of that.
        assertEquals(3.168, EnvRules.saturation(25), 0.001);
        assertEquals(1.267, EnvRules.vpd(25, 60), 0.001);
        assertEquals(0, EnvRules.vpd(20, 100), 1e-12);
    }

    @Test
    public void vpdNeedsTemperatureAndHumidityTakenTogether() {
        List<EnvReading> newestFirst = new ArrayList<>(Arrays.asList(
                reading(EnvMetric.AIR_TEMP, 25, TODAY, 720, 2),
                reading(EnvMetric.HUMIDITY, 60, TODAY, 720, 2),
                reading(EnvMetric.AIR_TEMP, 18, TODAY - 1, 480, 1)));
        Map<EnvMetric, EnvReading> latest = EnvRules.latest(newestFirst);
        assertEquals(25, latest.get(EnvMetric.AIR_TEMP).value, 0);
        assertEquals(1.267, EnvRules.latestVpd(latest), 0.001);
        // Humidity taken at another time: no VPD rather than mixing readings.
        newestFirst.set(1, reading(EnvMetric.HUMIDITY, 60, TODAY, 600, 3));
        assertTrue(Double.isNaN(EnvRules.latestVpd(EnvRules.latest(newestFirst))));
        assertEquals(EnvRules.Level.GOOD, EnvRules.assessVpd(1.0).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assessVpd(0.2).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assessVpd(2.0).level);
    }

    @Test
    public void airTemperatureAgainstCropNeeds() {
        List<EnvOverview.Crop> one = Collections.singletonList(BROCCOLI);
        assertEquals(EnvRules.Level.ALERT, EnvRules.assess(EnvMetric.AIR_TEMP, 2, one, EnvironmentType.GREENHOUSE).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.AIR_TEMP, 12, one, EnvironmentType.GREENHOUSE).level);
        assertEquals(EnvRules.Level.GOOD, EnvRules.assess(EnvMetric.AIR_TEMP, 18, one, EnvironmentType.GREENHOUSE).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.AIR_TEMP, 24, one, EnvironmentType.GREENHOUSE).level);
        EnvRules.Assessment hot = EnvRules.assess(EnvMetric.AIR_TEMP, 32, one, EnvironmentType.GREENHOUSE);
        assertEquals(EnvRules.Level.ALERT, hot.level);
        assertTrue(hot.message.contains("Broccoli"));
        // Two crops: the shared optimum is 18–20 °C, and the warmer-loving crop sets the cold limit.
        List<EnvOverview.Crop> two = Arrays.asList(BROCCOLI, TOMATO);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.AIR_TEMP, 16, two, null).level);
        assertTrue(EnvRules.assess(EnvMetric.AIR_TEMP, 19, two, null).message.contains("18–20"));
        EnvRules.Assessment cold = EnvRules.assess(EnvMetric.AIR_TEMP, 8, two, null);
        assertEquals(EnvRules.Level.ALERT, cold.level);
        assertTrue(cold.message.contains("Tomato"));
        assertEquals(EnvRules.Level.INFO, EnvRules.assess(EnvMetric.AIR_TEMP, 18, Collections.<EnvOverview.Crop>emptyList(), null).level);
    }

    @Test
    public void lightAndPhUseCropDataOrSolutionRange() {
        List<EnvOverview.Crop> two = Arrays.asList(BROCCOLI, TOMATO);
        EnvRules.Assessment low = EnvRules.assess(EnvMetric.DLI, 15, two, null);
        assertEquals(EnvRules.Level.CAUTION, low.level);
        assertTrue(low.message.contains("Tomato"));
        assertEquals(EnvRules.Level.GOOD, EnvRules.assess(EnvMetric.DLI, 22, two, null).level);
        // Soil pH: the overlap of 6.0–7.0 and 5.8–6.8 is 6.0–6.8.
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.PH, 5.9, two, EnvironmentType.OUTDOOR_FARM).level);
        assertEquals(EnvRules.Level.GOOD, EnvRules.assess(EnvMetric.PH, 6.5, two, EnvironmentType.OUTDOOR_FARM).level);
        // Nutrient solution: 5.5–6.5 whatever the crop.
        assertEquals(EnvRules.Level.GOOD, EnvRules.assess(EnvMetric.PH, 5.9, two, EnvironmentType.HYDROPONICS).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.PH, 6.8, two, EnvironmentType.HYDROPONICS).level);
    }

    @Test
    public void generalGuidanceLevels() {
        List<EnvOverview.Crop> none = Collections.emptyList();
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.CO2, 300, none, null).level);
        assertEquals(EnvRules.Level.GOOD, EnvRules.assess(EnvMetric.CO2, 800, none, null).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.CO2, 2500, none, null).level);
        assertEquals(EnvRules.Level.ALERT, EnvRules.assess(EnvMetric.CO2, 6000, none, null).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.WATER_TEMP, 27, none, EnvironmentType.HYDROPONICS).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.AIR_SPEED, 0.1, none, EnvironmentType.GREENHOUSE).level);
        assertEquals(EnvRules.Level.INFO, EnvRules.assess(EnvMetric.AIR_SPEED, 0.1, none, EnvironmentType.OUTDOOR_FARM).level);
        assertEquals(EnvRules.Level.INFO, EnvRules.assess(EnvMetric.EC, 3, none, EnvironmentType.OUTDOOR_FARM).level);
        assertEquals(EnvRules.Level.CAUTION, EnvRules.assess(EnvMetric.EC, 5, none, EnvironmentType.HYDROPONICS).level);
        assertEquals(EnvRules.Level.INFO, EnvRules.assess(EnvMetric.SOIL_MOISTURE, 30, none, null).level);
    }

    @Test
    public void entriesGroupReadingsSavedTogetherAndSeriesIsOldestFirst() {
        List<EnvReading> newestFirst = Arrays.asList(
                reading(EnvMetric.HUMIDITY, 60, TODAY, 720, 2),
                reading(EnvMetric.AIR_TEMP, 25, TODAY, 720, 2),
                reading(EnvMetric.AIR_TEMP, 18, TODAY - 1, 480, 1),
                reading(EnvMetric.AIR_TEMP, 10, TODAY - 40, 480, 0));
        List<List<EnvReading>> entries = EnvRules.entries(newestFirst);
        assertEquals(3, entries.size());
        assertEquals(2, entries.get(0).size());
        assertEquals(EnvMetric.AIR_TEMP, entries.get(0).get(0).metric); // sorted by measure within an entry
        List<EnvReading> series = EnvRules.series(newestFirst, EnvMetric.AIR_TEMP, TODAY, 30);
        assertEquals(2, series.size());
        assertEquals(18, series.get(0).value, 0);
        assertEquals(25, series.get(1).value, 0);
    }
}
