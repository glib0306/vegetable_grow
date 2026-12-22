package com.vgi.domain.models;

/** A packet or batch of seed of one crop (FR-016 seed inventory). Quantity is a count of seeds. */
public class SeedLot {
    public long id;
    public long speciesId;
    public String speciesName;
    public String variety;
    public String supplier;
    public String lotCode;
    /** Seeds bought or received. */
    public int seedsReceived;
    /** Seeds left: received minus seeds sown from this lot (worked out from the sowings). */
    public int seedsLeft;
    public long receivedDay;
    /** Packed-for or use-by date as an epoch day, null when not given. */
    public Long useByDay;
    /** Germination rate printed on the packet, NaN when not given. */
    public double claimedGerminationPct = Double.NaN;
    public String notes;

    /** "Broccoli 'Calabrese' · lot A12" */
    public String label() {
        StringBuilder b = new StringBuilder(speciesName == null ? "Seed" : speciesName);
        if (variety != null) b.append(" '").append(variety).append("'");
        if (lotCode != null) b.append(" · lot ").append(lotCode);
        return b.toString();
    }
}
