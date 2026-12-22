package com.vgi.domain.models;

/**
 * FR-035 roles. The codes match the rows seeded in the {@code roles} table.
 * What each role may do is decided here, in one place, so the rules stay the same on every screen.
 */
public enum Role {
    ADMINISTRATOR("Administrator", "Everything, including users, the app lock, backups and restores."),
    FARM_OWNER("Farm owner", "All records, backups and restores. Cannot manage users."),
    FARMER("Farmer", "Adds and changes records."),
    GREENHOUSE_OPERATOR("Greenhouse operator", "Adds and changes records."),
    APARTMENT_GARDENER("Apartment gardener", "Adds and changes records."),
    RESEARCHER("Researcher", "Adds and changes records and exports reports."),
    STUDENT("Student", "Adds and changes records."),
    READ_ONLY("Read-only", "Views records and exports reports. Cannot change anything.");

    public final String label;
    public final String rights;

    Role(String label, String rights) {
        this.label = label;
        this.rights = rights;
    }

    /** Add, change and delete farm records. */
    public boolean canEdit() { return this != READ_ONLY; }

    /** Create, restore and schedule backups, and import backup files. */
    public boolean canManageData() { return this == ADMINISTRATOR || this == FARM_OWNER; }

    /** Add, change and remove users, reset their PINs, and turn the app lock on or off. */
    public boolean canManageUsers() { return this == ADMINISTRATOR; }

    public static Role fromCode(String code) {
        for (Role r : values()) if (r.name().equals(code)) return r;
        return READ_ONLY;   // An unknown code gets the least access, never more.
    }
}
