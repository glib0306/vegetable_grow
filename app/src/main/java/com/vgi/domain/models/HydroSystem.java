package com.vgi.domain.models;

/** A hydroponic or aeroponic system (FR-012, FR-013): what it is, how big, and its misting cycle. */
public class HydroSystem {
    public enum Type {
        NFT("NFT (nutrient film)", false), DWC("Deep water culture", false), DRIP("Drip / recirculating", false),
        EBB_FLOW("Ebb and flow", false), WICK("Wick", false), KRATKY("Kratky (static)", false),
        DUTCH_BUCKET("Dutch bucket", false),
        // AEROPONIC keeps its stored code; it is the common low-pressure kind.
        AEROPONIC("Aeroponic, low pressure", true), AEROPONIC_HP("Aeroponic, high pressure", true);

        private final String label;
        public final boolean misting;

        Type(String label, boolean misting) {
            this.label = label;
            this.misting = misting;
        }

        public String label() { return label; }

        public static Type fromCode(String code) {
            try {
                return valueOf(code);
            } catch (RuntimeException e) {
                return DWC;
            }
        }
    }

    public long id;
    public long locationId;
    public String locationName;
    public String name;
    public Type type = Type.DWC;
    public double reservoirLitres;
    /** Plant sites (net pots, holes or slots), 0 when not given. */
    public int sites;
    /** Aeroponic misting cycle in seconds on and off, 0 when not set. */
    public int mistOnSec, mistOffSec;
    public String notes;
    public boolean active = true;
}
