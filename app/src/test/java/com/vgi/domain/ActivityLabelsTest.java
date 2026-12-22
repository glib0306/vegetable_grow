package com.vgi.domain;

import static org.junit.Assert.assertEquals;

import com.vgi.domain.usecases.ActivityLabels;

import org.junit.Test;

public class ActivityLabelsTest {
    @Test
    public void methodNamesBecomeSentences() {
        assertEquals("Added soil test", ActivityLabels.label("addSoilTest"));
        assertEquals("Deleted reservoir event", ActivityLabels.label("deleteReservoirEvent"));
        assertEquals("Recorded harvest", ActivityLabels.label("recordHarvest"));
        assertEquals("Changed ET₀", ActivityLabels.label("setEt0"));
        assertEquals("Planted a batch from the plan", ActivityLabels.label("plantFromPlan"));
        assertEquals("Transplanted from the nursery", ActivityLabels.label("transplant"));
        assertEquals("Changed records", ActivityLabels.label(""));
    }
}
