package com.vgi.domain.models;

/** A visible sign the grower can tick in the symptom checker. */
public class Symptom {
    public enum Group {
        PESTS("Pests seen"), LEAVES("Leaves"), PLANT("Stems and whole plant"), ROOTS("Roots"), FRUIT("Fruit");

        private final String label;
        Group(String label) { this.label = label; }
        public String label() { return label; }
    }

    public final String code;
    public final Group group;
    public final String label;

    public Symptom(String code, Group group, String label) {
        this.code = code;
        this.group = group;
        this.label = label;
    }
}
