package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

public class SuitabilityResult {
    public enum Rating { SUITABLE, MARGINAL, UNSUITABLE }

    public final VegetableSpecies species;
    public int score = 100;
    public final List<String> warnings = new ArrayList<>();
    public final List<String> recommendations = new ArrayList<>();
    public boolean blocking;

    public SuitabilityResult(VegetableSpecies species) {
        this.species = species;
    }

    public Rating getRating() {
        if (blocking || score < 40) return Rating.UNSUITABLE;
        if (score < 75) return Rating.MARGINAL;
        return Rating.SUITABLE;
    }
}
