package com.vgi.domain;

import com.vgi.domain.models.VegetableSpecies;

final class TestData {
    private TestData() { }

    static VegetableSpecies tomato() {
        VegetableSpecies s = new VegetableSpecies();
        s.id = 1; s.commonName = "Tomato"; s.scientificName = "Solanum lycopersicum";
        s.tempMinC = 10; s.tempOptLowC = 21; s.tempOptHighC = 27; s.tempMaxC = 35; s.baseTempC = 10;
        s.minLightHours = 8; s.dliMin = 20; s.phMin = 6.0; s.phMax = 6.8;
        s.daysToMaturityMin = 60; s.daysToMaturityMax = 85;
        s.inRowSpacingCm = 45; s.rowSpacingCm = 90; s.minContainerLitres = 20;
        s.cropCoefficientMid = 1.15; s.yieldKgPerM2Min = 4; s.yieldKgPerM2Max = 10;
        s.containerSuitable = true; s.hydroponicSuitable = true;
        return s;
    }

    static VegetableSpecies lettuce() {
        VegetableSpecies s = new VegetableSpecies();
        s.id = 2; s.commonName = "Lettuce";
        s.tempMinC = 4; s.tempOptLowC = 15; s.tempOptHighC = 20; s.tempMaxC = 27; s.baseTempC = 4;
        s.minLightHours = 6; s.dliMin = 12; s.phMin = 6.0; s.phMax = 7.0;
        s.daysToMaturityMin = 45; s.daysToMaturityMax = 75;
        s.inRowSpacingCm = 25; s.rowSpacingCm = 30; s.minContainerLitres = 3;
        s.cropCoefficientMid = 1.0; s.yieldKgPerM2Min = 2; s.yieldKgPerM2Max = 4;
        s.containerSuitable = true; s.hydroponicSuitable = true;
        return s;
    }

    static VegetableSpecies pumpkin() {
        VegetableSpecies s = tomato();
        s.id = 3; s.commonName = "Pumpkin";
        s.inRowSpacingCm = 120; s.rowSpacingCm = 180; s.minContainerLitres = 100;
        s.containerSuitable = false; s.hydroponicSuitable = false;
        return s;
    }
}
