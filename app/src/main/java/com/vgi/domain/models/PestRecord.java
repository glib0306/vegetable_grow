package com.vgi.domain.models;

/** A scouting (monitoring) observation or a treatment at a location (FR-023). */
public class PestRecord {
    public enum Kind { OBSERVATION, TREATMENT }

    public enum Method {
        CULTURAL("Cultural", "Rotation, removing infected plants, hygiene, spacing, resistant varieties."),
        MECHANICAL("Mechanical", "Hand-picking, washing off, traps, barriers and insect nets."),
        BIOLOGICAL("Biological", "Natural enemies, Bt and other biological products."),
        CHEMICAL("Chemical", "A pesticide. Note the product, rate and pre-harvest interval from its label; "
                + "do not harvest before that interval has passed.");

        private final String label, examples;
        Method(String label, String examples) { this.label = label; this.examples = examples; }
        public String label() { return label; }
        public String examples() { return examples; }

        public static Method fromCode(String code) {
            for (Method m : values()) if (m.name().equals(code)) return m;
            return null;
        }
    }

    public long id;
    public Kind kind = Kind.OBSERVATION;
    public long locationId;
    public String locationName;
    public Long batchId;
    public String cropName;
    public long day;
    /** Library code, or null for a problem not in the library. */
    public String problemCode;
    public String problemName;
    /** 1 (trace) to 5 (severe), or 0 when not recorded. */
    public int severity;
    /** Share of plants affected in %, NaN when not recorded. */
    public double incidencePct = Double.NaN;
    /** Pests counted per plant or per trap, NaN when not recorded. */
    public double count = Double.NaN;
    public Method method;
    /** What was done (treatments). */
    public String treatment;
    public String notes;

    public static final String[] SEVERITY = {"Not recorded", "1 · Trace", "2 · Light", "3 · Moderate", "4 · Heavy", "5 · Severe"};
}
