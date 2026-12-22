package com.vgi.domain.models;

import java.util.ArrayList;
import java.util.List;

/** Everything the batch screen shows: the batch with its harvest totals, its crop and its observations. */
public class BatchDetail {
    public PlantingBatch batch;
    public VegetableSpecies species;
    /** Oldest first. */
    public final List<GrowthObservation> observations = new ArrayList<>();
    /** FR-028 forecast inputs: the location's area, air temperatures logged there since planting, and the
     *  marketable kg per plant of earlier finished batches of the same crop. */
    public double locationAreaM2;
    public final List<Double> airTemps = new ArrayList<>();
    public final List<Double> pastKgPerPlant = new ArrayList<>();
}
