package com.vgi.domain.models;

import java.util.List;

/** FR-035 the users screen: everyone on this phone, who is using the app, and the lock setting. */
public class AccessOverview {
    public List<UserAccount> users;
    public UserAccount current;
    public boolean lockOn;
}
