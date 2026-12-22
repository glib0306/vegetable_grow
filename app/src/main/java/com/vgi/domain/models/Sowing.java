package com.vgi.domain.models;

/** Seeds sown in the nursery (FR-016 germination records), followed until transplanting. */
public class Sowing {
    public enum Status {
        GROWING("In the nursery"), TRANSPLANTED("Transplanted"), FAILED("Ended");

        private final String label;

        Status(String label) { this.label = label; }

        public String label() { return label; }
    }

    public long id;
    public long speciesId;
    public String speciesName;
    /** Seed lot the seeds came from, null for seed not in the inventory. */
    public Long seedLotId;
    public String seedLotLabel;
    /** Where the trays are kept; its environment readings show nursery temperature and humidity. */
    public Long locationId;
    public String locationName;
    public long sownDay;
    public int seedsSown;
    /** Tray, pots or medium, free text. */
    public String container;
    public long plannedTransplantDay;
    public Status status = Status.GROWING;
    public Long transplantedDay;
    public int transplantedCount;
    /** Planting batch created on transplanting. */
    public Long batchId;
    public String notes;

    /** Newest check: seedlings up so far, -1 before the first check. */
    public int germinated = -1;
    /** Day the first seedling was seen, null before. */
    public Long firstEmergenceDay;
    /** Newest seedling quality score 1–5, 0 when not scored. */
    public int quality;
}
