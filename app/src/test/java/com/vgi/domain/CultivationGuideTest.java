package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.CultivationGuide;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class CultivationGuideTest {

    private static VegetableSpecies crop(String name, String category) {
        VegetableSpecies s = new VegetableSpecies();
        s.commonName = name;
        s.category = category;
        s.tempMinC = 10; s.tempOptLowC = 21; s.tempOptHighC = 27; s.tempMaxC = 32; s.baseTempC = 10;
        s.minLightHours = 8; s.dliMin = 20; s.daysToMaturityMin = 60; s.daysToMaturityMax = 80;
        s.inRowSpacingCm = 45; s.rowSpacingCm = 90; s.cropCoefficientMid = 1.15; s.minContainerLitres = 20;
        return s;
    }

    private static List<String> names(List<CultivationGuide.Stage> stages) {
        List<String> out = new ArrayList<>();
        for (CultivationGuide.Stage s : stages) out.add(s.name);
        return out;
    }

    @Test
    public void fruitingCropCoversEveryStageOfTheSrs() {
        List<CultivationGuide.Stage> g = CultivationGuide.forCrop(crop("Tomato", "Fruit"), 4);
        List<String> n = names(g);
        for (String stage : new String[]{"Variety selection", "Seed selection", "Seed preparation", "Germination", "Nursery",
                "Transplanting", "Vegetative growth", "Flowering", "Fruiting", "Maturity and harvest", "Post-harvest"}) {
            assertTrue(stage + " in " + n, n.contains(stage));
        }
        String all = g.toString() + String.join(" ", allLines(g));
        assertTrue(all.contains("45 cm in the row"));               // spacing from the crop's data
        assertTrue(all.contains("4.6 mm a day"));                    // ET0 4 × Kc 1.15
        assertTrue(all.contains("blossom-end rot"));
        assertTrue(all.contains("10–13 °C"));                        // chilling-sensitive storage
        for (CultivationGuide.Stage s : g) assertFalse(s.name, s.lines.isEmpty());
    }

    @Test
    public void rootAndLeafyCropsGetTheirOwnStages() {
        List<String> carrot = names(CultivationGuide.forCrop(crop("Carrot", "Root"), 4));
        assertTrue(carrot.contains("Establishment"));                // direct sown: no nursery
        assertFalse(carrot.contains("Transplanting"));
        assertTrue(carrot.contains("Root or tuber bulking"));
        assertFalse(carrot.contains("Flowering"));
        List<String> lettuce = names(CultivationGuide.forCrop(crop("Lettuce", "Leafy"), 4));
        assertTrue(lettuce.contains("Harvest"));
        assertFalse(lettuce.contains("Fruiting"));
        List<CultivationGuide.Stage> potato = CultivationGuide.forCrop(crop("Potato", "Tuber"), 4);
        assertTrue(String.join(" ", allLines(potato)).contains("turn green"));
        assertEquals("Before sowing", potato.get(0).when);
    }

    private static List<String> allLines(List<CultivationGuide.Stage> g) {
        List<String> out = new ArrayList<>();
        for (CultivationGuide.Stage s : g) out.addAll(s.lines);
        return out;
    }
}
