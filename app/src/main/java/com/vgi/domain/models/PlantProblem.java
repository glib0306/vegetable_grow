package com.vgi.domain.models;

import java.util.List;

/** A pest, disease, nutrient deficiency or physiological disorder from the offline library (FR-022, FR-023). */
public class PlantProblem {
    public enum Type {
        PEST("Pest"), DISEASE("Disease"), DEFICIENCY("Nutrient deficiency"), DISORDER("Disorder");

        private final String label;
        Type(String label) { this.label = label; }
        public String label() { return label; }
    }

    public String code;
    public Type type;
    public String name;
    /** Organism or cause. */
    public String cause;
    /** Host plant families; empty means many vegetables. */
    public List<String> hostFamilies;
    public List<String> primary, secondary;
    public String lifeCycle, favouredBy, damage, monitoring, prevention, control, chemical;

    public boolean hosts(String family) {
        return hostFamilies.isEmpty() || family == null || hostFamilies.contains(family);
    }

    public String hostsLabel() {
        if (hostFamilies.isEmpty()) return "Many vegetables";
        StringBuilder b = new StringBuilder();
        for (String f : hostFamilies) b.append(b.length() > 0 ? ", " : "").append(familyLabel(f));
        return b.toString();
    }

    /** Plain-language name of a plant family as used in the vegetable dataset. */
    public static String familyLabel(String family) {
        switch (family) {
            case "Solanaceae": return "tomato family";
            case "Cucurbitaceae": return "cucumber and squash family";
            case "Brassicaceae": return "cabbage family";
            case "Fabaceae": return "beans and peas";
            case "Amaranthaceae": return "beet and spinach family";
            case "Amaryllidaceae": return "onion family";
            case "Apiaceae": return "carrot family";
            case "Asteraceae": return "lettuce family";
            case "Lamiaceae": return "basil and mint family";
            case "Malvaceae": return "okra";
            case "Poaceae": return "sweet corn";
            case "Convolvulaceae": return "sweet potato";
            default: return family;
        }
    }
}
