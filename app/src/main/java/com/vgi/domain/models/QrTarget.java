package com.vgi.domain.models;

/** FR-033 a record that can carry a QR label. */
public class QrTarget {

    public enum Kind {
        BATCH("B", "Planting batch"),
        LOCATION("L", "Location (field, bed, container…)"),
        HARVEST("H", "Harvest"),
        SEED_LOT("S", "Seed lot"),
        SYSTEM("E", "Equipment: hydroponic system"),
        SPECIES("V", "Crop variety");

        public final String code;
        public final String label;

        Kind(String code, String label) {
            this.code = code;
            this.label = label;
        }

        public static Kind fromCode(String code) {
            for (Kind k : values()) if (k.code.equals(code)) return k;
            return null;
        }
    }

    public Kind kind;
    public long id;
    public String title;
    public String subtitle;
    /** The batch of a harvest, or the location of a batch or system; 0 when none. */
    public long parentId;

    public QrTarget() { }

    public QrTarget(Kind kind, long id, String title, String subtitle) {
        this.kind = kind;
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
    }
}
