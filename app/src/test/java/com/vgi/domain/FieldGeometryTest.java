package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.usecases.FieldGeometry;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class FieldGeometryTest {

    /** Metres per degree of latitude on the mean sphere. */
    private static final double M_PER_DEG = Math.toRadians(1) * 6_371_008.8;

    /** A rectangle w × h metres with its south-west corner at (lat, lon). */
    private static List<double[]> rectangle(double lat, double lon, double w, double h) {
        double dLat = h / M_PER_DEG, dLon = w / (M_PER_DEG * Math.cos(Math.toRadians(lat + dLat / 2)));
        return Arrays.asList(new double[]{lat, lon}, new double[]{lat, lon + dLon},
                new double[]{lat + dLat, lon + dLon}, new double[]{lat + dLat, lon});
    }

    @Test
    public void rectangleAreaAndPerimeter() {
        for (double lat : new double[]{0, 37.5, -33.9, 60}) {
            List<double[]> field = rectangle(lat, 127.0, 100, 50);
            assertEquals("lat " + lat, 5000, FieldGeometry.areaM2(field), 5000 * 0.002);
            assertEquals("lat " + lat, 300, FieldGeometry.perimeterM(field), 300 * 0.002);
            assertFalse(FieldGeometry.selfIntersects(field));
        }
    }

    @Test
    public void orderMattersAndCrossingIsFound() {
        List<double[]> r = rectangle(37.5, 127, 100, 50);
        List<double[]> bowtie = Arrays.asList(r.get(0), r.get(2), r.get(1), r.get(3));
        assertTrue(FieldGeometry.selfIntersects(bowtie));
        assertEquals(0, FieldGeometry.areaM2(r.subList(0, 2)), 0);
        assertEquals(100, FieldGeometry.perimeterM(r.subList(0, 2)), 0.5);   // two points: their distance
        // A triangle is half the rectangle.
        assertEquals(2500, FieldGeometry.areaM2(Arrays.asList(r.get(0), r.get(1), r.get(2))), 10);
    }

    @Test
    public void crossesTheDateLine() {
        List<double[]> field = rectangle(-17.7, 179.9995, 100, 50);    // Fiji: the east edge passes 180°
        double[][] wrapped = new double[4][];
        for (int i = 0; i < 4; i++) {
            double[] p = field.get(i);
            wrapped[i] = new double[]{p[0], p[1] > 180 ? p[1] - 360 : p[1]};
        }
        assertEquals(5000, FieldGeometry.areaM2(Arrays.asList(wrapped)), 10);
    }

    @Test
    public void validation() {
        assertNull(FieldGeometry.validatePoint(37.5, 127));
        assertNotNull(FieldGeometry.validatePoint(91, 0));
        assertNotNull(FieldGeometry.validatePoint(0, -181));
        assertNotNull(FieldGeometry.validatePoint(Double.NaN, 0));
        assertEquals(10, FieldGeometry.differencePct(110, 100), 1e-9);
        assertTrue(Double.isNaN(FieldGeometry.differencePct(10, 0)));
        // Seoul to Washington, D.C. is about 11,150 km on the great circle.
        double d = FieldGeometry.distanceM(new double[]{37.5665, 126.978}, new double[]{38.9072, -77.0369});
        assertEquals(11_150_000, d, 60_000);
    }
}
