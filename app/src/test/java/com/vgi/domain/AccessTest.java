package com.vgi.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.vgi.domain.models.Role;
import com.vgi.domain.models.UserAccount;
import com.vgi.domain.usecases.AccessRules;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class AccessTest {

    private static List<UserAccount> users() {
        return new ArrayList<>(Arrays.asList(
                new UserAccount(1, "Owner", Role.ADMINISTRATOR, true),
                new UserAccount(2, "Mina", Role.FARMER, false),
                new UserAccount(3, "Guest", Role.READ_ONLY, false)));
    }

    @Test
    public void pinHashVerifiesOnlyTheRightPin() {
        String h = AccessRules.hashPin("2580");
        assertTrue(h.startsWith("pbkdf2-sha1$"));
        assertFalse(h.contains("2580"));
        assertTrue(AccessRules.verifyPin("2580", h));
        assertFalse(AccessRules.verifyPin("2581", h));
        assertFalse(AccessRules.verifyPin("2580", null));
        assertFalse(AccessRules.verifyPin("2580", "garbage"));
        // A fresh salt every time, so equal PINs do not give equal hashes.
        assertNotEquals(h, AccessRules.hashPin("2580"));
    }

    @Test
    public void pinRules() {
        assertNull(AccessRules.validatePin("2580", "2580"));
        assertNotNull(AccessRules.validatePin("258", null));        // too short
        assertNotNull(AccessRules.validatePin("123456789", null));  // too long
        assertNotNull(AccessRules.validatePin("25a0", null));       // not digits
        assertNotNull(AccessRules.validatePin("1111", null));       // repeated
        assertNotNull(AccessRules.validatePin("3456", null));       // counting
        assertEquals("The two PINs do not match.", AccessRules.validatePin("2580", "2581"));
    }

    @Test
    public void userRulesProtectTheLastAdministrator() {
        List<UserAccount> all = users();
        assertNull(AccessRules.validateUser("Sam", Role.RESEARCHER, 0, all));
        assertNotNull(AccessRules.validateUser(" mina ", Role.FARMER, 0, all));   // duplicate, any case
        assertNull(AccessRules.validateUser("Mina", Role.STUDENT, 2, all));       // keeping one's own name
        assertNotNull(AccessRules.validateUser("", Role.FARMER, 0, all));
        assertNotNull(AccessRules.validateUser("Owner", Role.FARM_OWNER, 1, all)); // only admin demoted
        assertNotNull(AccessRules.validateDelete(all.get(0), 2, false, all));      // only admin removed
        assertNotNull(AccessRules.validateDelete(all.get(1), 2, false, all));      // removing yourself
        assertNull(AccessRules.validateDelete(all.get(2), 1, false, all));
        all.add(new UserAccount(4, "Second", Role.ADMINISTRATOR, false));
        assertNull(AccessRules.validateUser("Owner", Role.FARM_OWNER, 1, all));
        // With the lock on, the only administrator with a PIN must stay.
        assertNotNull(AccessRules.validateDelete(all.get(0), 4, true, all));
        assertNotNull(AccessRules.validateRemovePin(all.get(0), true, all));
        assertNull(AccessRules.validateRemovePin(all.get(0), false, all));
    }

    @Test
    public void lockNeedsAnAdministratorWithAPin() {
        List<UserAccount> all = users();
        assertNull(AccessRules.validateLockOn(all));
        all.get(0).hasPin = false;
        assertNotNull(AccessRules.validateLockOn(all));
    }

    @Test
    public void rolesAndWaits() {
        assertFalse(Role.READ_ONLY.canEdit());
        assertTrue(Role.STUDENT.canEdit());
        assertTrue(Role.FARM_OWNER.canManageData());
        assertFalse(Role.FARM_OWNER.canManageUsers());
        assertFalse(Role.RESEARCHER.canManageData());
        assertEquals(Role.READ_ONLY, Role.fromCode("SOMETHING_ELSE"));
        assertEquals(0, AccessRules.waitAfter(4));
        assertEquals(30_000L, AccessRules.waitAfter(5));
        assertEquals(60_000L, AccessRules.waitAfter(6));
        assertEquals(AccessRules.MAX_WAIT_MS, AccessRules.waitAfter(40));
    }
}
