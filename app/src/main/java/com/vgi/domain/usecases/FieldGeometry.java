package com.vgi.domain.usecases;

import java.util.ArrayList;
import java.util.List;

/**
 * FR-006 field boundaries: area and perimeter of a polygon of GPS points. Points are projected onto a
 * flat plane around their centre (equirectangular), which is accurate to well under 1 % for fields up to
 * several kilometres across; the area then comes from the shoelace formula.
 */
public final class FieldGeometry {

    /** Mean Earth radius, metres. */
    static final double R = 6_371_008.8;
    public static final int MAX_POINTS = 200;

    private FieldGeometry() { }

    public static String validatePoint(double lat, double lon) {
        if (Double.isNaN(lat) || lat < -90 || lat > 90) return "Latitude must be from -90 to 90 degrees.";
        if (Double.isNaN(lon) || lon < -180 || lon > 180) return "Longitude must be from -180 to 180 degrees.";
        return null;
    }

    /** Points as {x, y} in metres around the centre of the points. */
    public static List<double[]> project(List<double[]> latLon) {
        List<double[]> out = new ArrayList<>();
        if (latLon.isEmpty()) return out;
        // The centre longitude is averaged as offsets from the first point, so a field across the
        // 180° meridian is not centred on the far side of the Earth.
        double lat0 = 0, offset = 0, first = latLon.get(0)[1];
        for (double[] p : latLon) {
            lat0 += p[0];
            offset += wrap(p[1] - first);
        }
        lat0 /= latLon.size();
        double lon0 = first + offset / latLon.size();
        double cos = Math.cos(Math.toRadians(lat0));
        for (double[] p : latLon) {
            double dLon = wrap(p[1] - lon0);
            out.add(new double[]{Math.toRadians(dLon) * R * cos, Math.toRadians(p[0] - lat0) * R});
        }
        return out;
    }

    /** A longitude difference brought into -180..180 degrees. */
    private static double wrap(double d) {
        while (d > 180) d -= 360;
        while (d < -180) d += 360;
        return d;
    }

    /** Area in m² of the polygon through the points in order; 0 for fewer than 3 points. */
    public static double areaM2(List<double[]> latLon) {
        if (latLon.size() < 3) return 0;
        List<double[]> xy = project(latLon);
        double sum = 0;
        for (int i = 0; i < xy.size(); i++) {
            double[] a = xy.get(i), b = xy.get((i + 1) % xy.size());
            sum += a[0] * b[1] - b[0] * a[1];
        }
        return Math.abs(sum) / 2;
    }

    /** Length of the closed outline in metres; for 2 points, the distance between them. */
    public static double perimeterM(List<double[]> latLon) {
        if (latLon.size() < 2) return 0;
        List<double[]> xy = project(latLon);
        double sum = 0;
        int n = xy.size(), edges = n == 2 ? 1 : n;
        for (int i = 0; i < edges; i++) {
            double[] a = xy.get(i), b = xy.get((i + 1) % n);
            sum += Math.hypot(b[0] - a[0], b[1] - a[1]);
        }
        return sum;
    }

    /** True when two edges of the closed outline cross, so the area would be wrong. */
    public static boolean selfIntersects(List<double[]> latLon) {
        int n = latLon.size();
        if (n < 4) return false;
        List<double[]> xy = project(latLon);
        for (int i = 0; i < n; i++) {
            double[] a = xy.get(i), b = xy.get((i + 1) % n);
            for (int j = i + 1; j < n; j++) {
                if (j == i + 1 || (i == 0 && j == n - 1)) continue;   // neighbouring edges share a corner
                double[] c = xy.get(j), d = xy.get((j + 1) % n);
                if (cross(a, b, c, d)) return true;
            }
        }
        return false;
    }

    private static boolean cross(double[] a, double[] b, double[] c, double[] d) {
        double d1 = orient(c, d, a), d2 = orient(c, d, b), d3 = orient(a, b, c), d4 = orient(a, b, d);
        return ((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0));
    }

    private static double orient(double[] p, double[] q, double[] r) {
        return (q[0] - p[0]) * (r[1] - p[1]) - (q[1] - p[1]) * (r[0] - p[0]);
    }

    /** Great-circle distance in metres (haversine), correct at any distance. */
    public static double distanceM(double[] a, double[] b) {
        double dLat = Math.toRadians(b[0] - a[0]), dLon = Math.toRadians(b[1] - a[1]);
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a[0])) * Math.cos(Math.toRadians(b[0])) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * R * Math.asin(Math.min(1, Math.sqrt(h)));
    }

    /** How far the measured area is from the area entered for the location, in % of the entered area. */
    public static double differencePct(double measured, double entered) {
        if (entered <= 0 || measured <= 0) return Double.NaN;
        return (measured - entered) / entered * 100;
    }
}
