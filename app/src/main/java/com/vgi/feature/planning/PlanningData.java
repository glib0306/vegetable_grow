package com.vgi.feature.planning;

import com.vgi.domain.models.VegetableSpecies;

import java.util.List;

/** Finds a species in a loaded list. */
final class PlanningData {
    private PlanningData() { }

    static VegetableSpecies find(List<VegetableSpecies> all, long id, String fallbackName) {
        if (all == null || all.isEmpty()) return null;
        for (VegetableSpecies s : all) if (s.id == id) return s;
        for (VegetableSpecies s : all) if (s.commonName.equalsIgnoreCase(fallbackName)) return s;
        return all.get(0);
    }

    /** Fruit-bearing crops pass through flowering; leaf, root and bulb crops are harvested before. */
    static boolean fruiting(VegetableSpecies s) {
        String c = s.category == null ? "" : s.category;
        return c.equals("Fruit") || c.equals("Legume") || c.equals("Grain");
    }
}
