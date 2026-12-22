package com.vgi.domain.models;

import com.vgi.domain.usecases.IrrigationCalculator;

/** How water is applied (FR-021). Codes match the irrigation calculator's efficiency table. */
public enum IrrigationMethod {
    DRIP("Drip"), SPRINKLER("Sprinkler"), MANUAL("Manual (can or hose)"), HYDROPONIC("Hydroponic / reservoir top-up");

    private final String label;
    IrrigationMethod(String label) { this.label = label; }

    public String label() { return label; }

    /** Share of the applied water that reaches the root zone (typical values). */
    public double efficiency() { return IrrigationCalculator.efficiencyFor(name()); }

    public static IrrigationMethod fromCode(String code) {
        for (IrrigationMethod m : values()) if (m.name().equals(code)) return m;
        return MANUAL;
    }

    /** A sensible first choice for a location's environment. */
    public static IrrigationMethod defaultFor(EnvironmentType env) {
        if (env == null) return MANUAL;
        if (env.isSoilless()) return HYDROPONIC;
        if (env.isContainerBased()) return MANUAL;
        return DRIP;
    }
}
