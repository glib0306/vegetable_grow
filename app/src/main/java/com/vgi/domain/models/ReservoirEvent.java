package com.vgi.domain.models;

/** Something done to a system's reservoir or roots (FR-012): fill, top-up, change, adjustment or root check. */
public class ReservoirEvent {
    public enum Kind {
        CHANGE("Full solution change"), TOP_UP("Top-up"), ADJUST("pH or EC adjusted"), ROOT_CHECK("Root check"),
        CLEAN("System cleaned");

        private final String label;

        Kind(String label) { this.label = label; }

        public String label() { return label; }

        public static Kind fromCode(String code) {
            try {
                return valueOf(code);
            } catch (RuntimeException e) {
                return ADJUST;
            }
        }
    }

    public static final String[] ROOTS = {"", "Brown, slimy, smelly", "Brown patches", "Some discoloured tips",
            "Mostly white", "White and firm"};

    public long id;
    public long systemId;
    public long day;
    public Kind kind = Kind.CHANGE;
    /** Solution added, NaN when not recorded. */
    public double litres = Double.NaN;
    /** Nutrient product and dose, free text. */
    public String recipe;
    public double phAfter = Double.NaN, ecAfter = Double.NaN;
    /** Root health 1–5 for root checks, 0 otherwise. */
    public int roots;
    public String notes;
}
