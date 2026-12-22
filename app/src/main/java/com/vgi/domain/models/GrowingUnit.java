package com.vgi.domain.models;

/** FR-006 to FR-011 a part of a location where plants grow: a zone, bed, container group, rack and so on. */
public class GrowingUnit {

    public enum Kind {
        FIELD("Field", false), ZONE("Zone", false), BED("Bed", false), RAISED_BED("Raised bed", false),
        CONTAINER("Containers", true), WINDOW("Window sill", false), TERRACE("Terrace", false),
        RACK("Rack", false), TRAY("Trays", true);

        public final String label;
        /** Counted by the piece, with a volume each, rather than measured as an area. */
        public final boolean counted;

        Kind(String label, boolean counted) {
            this.label = label;
            this.counted = counted;
        }

        public static Kind fromCode(String c) {
            for (Kind k : values()) if (k.name().equals(c)) return k;
            return BED;
        }
    }

    public long id;
    public long locationId;
    public Kind kind;
    public String name;
    public double lengthM = Double.NaN;
    public double widthM = Double.NaN;
    /** Litres per container or tray. */
    public double volumeL = Double.NaN;
    public int quantity = 1;
    /** Racks: growing levels stacked on the footprint. */
    public int levels = 1;
    public String media;
    public String notes;
    /** Batches planted in this unit, how many are growing, and their marketable harvest (kg). */
    public int batches, activeBatches;
    public double marketableKg;
    /** FR-011 per-unit records: watering in the last 30 days and reading entries (filled with the site). */
    public int recentWaterings, readingEntries;
    public double recentLitres;
    public long lastReadingDay;

    /** Floor area the unit covers, m² (NaN when its dimensions are not known). */
    public double footprintM2() {
        if (Double.isNaN(lengthM) || Double.isNaN(widthM)) return Double.NaN;
        return lengthM * widthM * Math.max(1, quantity);
    }

    /** Growing surface: the footprint times the rack levels. */
    public double growingAreaM2() {
        double f = footprintM2();
        return Double.isNaN(f) ? f : f * Math.max(1, levels);
    }

    public double totalVolumeL() {
        return Double.isNaN(volumeL) ? Double.NaN : volumeL * Math.max(1, quantity);
    }
}
