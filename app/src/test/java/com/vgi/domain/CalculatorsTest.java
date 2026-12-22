package com.vgi.domain;

import com.vgi.domain.usecases.ContainerCalculator;
import com.vgi.domain.usecases.EconomicsCalculator;
import com.vgi.domain.usecases.IrrigationCalculator;
import com.vgi.domain.usecases.SpacingCalculator;
import com.vgi.domain.usecases.SpacingCalculator.Layout;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** SRS 12.3 scientific calculation testing, against hand-computed values. */
public class CalculatorsTest {
    private static final double EPS = 1e-6;

    @Test public void rectangularDensity() {
        // 50 x 50 cm -> 0.25 m2 per plant -> 4 plants/m2
        assertEquals(4.0, SpacingCalculator.plantsPerSquareMetre(50, 50, Layout.RECTANGULAR), EPS);
    }

    @Test public void triangularDensityIsAbout15PercentHigher() {
        double sq = SpacingCalculator.plantsPerSquareMetre(30, 30, Layout.RECTANGULAR);
        double tri = SpacingCalculator.plantsPerSquareMetre(30, 30, Layout.TRIANGULAR);
        assertEquals(2.0 / Math.sqrt(3), tri / sq, EPS);
    }

    @Test public void plantsForAreaWithAccess() {
        // 10 m2, 20% paths -> 8 m2 x 4/m2 = 32
        assertEquals(32, SpacingCalculator.plantsForArea(10, 0.2, 50, 50, Layout.RECTANGULAR));
    }

    @Test public void bedGridUsesWholePlants() {
        // 3 m / 0.45 = 6.67 -> 6 per row ; 1.2 m / 0.6 = 2 rows
        assertEquals(12, SpacingCalculator.maxPlantsInBed(3, 1.2, 45, 60));
    }

    @Test public void seedsRequiredRoundsUp() {
        // 100 / 0.8 = 125, +10% = 137.5 -> 138
        assertEquals(138, SpacingCalculator.seedsRequired(100, 0.8, 0.10));
    }

    @Test(expected = IllegalArgumentException.class)
    public void spacingRejectsZero() {
        SpacingCalculator.plantsPerSquareMetre(0, 30, Layout.RECTANGULAR);
    }

    @Test public void containerVolumes() {
        assertEquals(54.0, ContainerCalculator.rectangularLitres(60, 30, 30), EPS);
        assertEquals(Math.PI * 15 * 15 * 30 / 1000, ContainerCalculator.cylindricalLitres(30, 30), EPS);
        // Tapered pot with equal diameters equals a cylinder
        assertEquals(ContainerCalculator.cylindricalLitres(30, 30), ContainerCalculator.taperedLitres(30, 30, 30), EPS);
        assertEquals(16, ContainerCalculator.plantsByVolume(54, 3));
        assertEquals(0, ContainerCalculator.plantsByVolume(10, 20));
    }

    @Test public void irrigation() {
        assertEquals(5.75, IrrigationCalculator.cropEvapotranspirationMm(5, 1.15), EPS);
        assertEquals(0, IrrigationCalculator.netIrrigationMm(3, 5), EPS);
        // 4 mm over 10 m2 = 40 L net; at 80% efficiency = 50 L
        assertEquals(50, IrrigationCalculator.grossLitres(4, 10, 0.8), EPS);
        assertEquals(0.9, IrrigationCalculator.efficiencyFor("DRIP"), EPS);
    }

    @Test public void economics() {
        EconomicsCalculator.Result r = EconomicsCalculator.calculate(200, 150, 110, 4, 120);
        assertEquals(440, r.revenue, EPS);
        assertEquals(350, r.totalCost, EPS);
        assertEquals(240, r.grossProfit, EPS);
        assertEquals(90, r.netProfit, EPS);
        assertEquals(350.0 / 120, r.costPerKg, EPS);
        assertEquals(90.0 / 440 * 100, r.marginPercent, EPS);
        assertTrue(Double.isNaN(EconomicsCalculator.calculate(10, 0, 0, 0, 0).costPerKg));
    }
}
