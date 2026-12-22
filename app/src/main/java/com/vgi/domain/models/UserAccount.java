package com.vgi.domain.models;

/** A local user of this phone (FR-035). The PIN hash never leaves the data layer. */
public class UserAccount {
    public long id;
    public String name;
    public Role role;
    public boolean hasPin;
    public long createdAt;

    public UserAccount() { }

    public UserAccount(long id, String name, Role role, boolean hasPin) {
        this.id = id;
        this.name = name;
        this.role = role;
        this.hasPin = hasPin;
    }
}
