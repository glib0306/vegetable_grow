package com.vgi.domain.models;

/** A saved symptom-checker result (FR-022 diagnostic history). */
public class Diagnosis {
    public long id;
    public long day;
    public String cropName;
    /** Symptom codes, comma-separated as stored. */
    public String symptoms;
    public String topCode, topName;
    /** Symptom match score of the top result, 0–1. */
    public double score;
    public String notes;
}
