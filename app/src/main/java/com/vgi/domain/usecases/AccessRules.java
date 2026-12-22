package com.vgi.domain.usecases;

import com.vgi.domain.models.Role;
import com.vgi.domain.models.UserAccount;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.List;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * FR-035 local users, roles and PINs. Everything here is offline: the PIN is stored only as a
 * salted PBKDF2 hash in the app's database, and there is no account on any server.
 */
public final class AccessRules {

    public static final int NAME_MAX = 40;
    public static final int PIN_MIN = 4;
    public static final int PIN_MAX = 8;
    /** Wrong PINs allowed before the wait starts. */
    public static final int FREE_ATTEMPTS = 5;
    public static final long FIRST_WAIT_MS = 30_000L;
    public static final long MAX_WAIT_MS = 15 * 60_000L;
    /** The lock comes back after the app has been in the background this long. */
    public static final long RELOCK_AFTER_MS = 5 * 60_000L;

    static final int ITERATIONS = 20_000;
    private static final String SCHEME = "pbkdf2-sha1";

    public static final String READ_ONLY_MESSAGE =
            "A read-only user can view records and export reports, not change them.";
    public static final String NOT_ADMIN_MESSAGE = "Only an administrator can manage users and the app lock.";

    private AccessRules() { }

    // ---- Validation ----

    /** {@code editingId} is 0 for a new user. */
    public static String validateUser(String name, Role role, long editingId, List<UserAccount> all) {
        if (name == null || name.trim().isEmpty()) return "Enter a name for the user.";
        if (name.trim().length() > NAME_MAX) return "The name is too long; keep it to " + NAME_MAX + " characters.";
        if (role == null) return "Choose a role.";
        for (UserAccount u : all) {
            if (u.id != editingId && u.name.trim().equalsIgnoreCase(name.trim())) {
                return "Another user already has this name.";
            }
        }
        if (editingId != 0) {
            UserAccount old = find(all, editingId);
            if (old != null && old.role == Role.ADMINISTRATOR && role != Role.ADMINISTRATOR
                    && admins(all) == 1) {
                return "This is the only administrator. Make another user an administrator first.";
            }
        }
        return null;
    }

    public static String validatePin(String pin, String repeat) {
        if (pin == null || pin.isEmpty()) return "Enter a PIN.";
        if (pin.length() < PIN_MIN || pin.length() > PIN_MAX) {
            return "The PIN must be " + PIN_MIN + " to " + PIN_MAX + " digits.";
        }
        for (int i = 0; i < pin.length(); i++) {
            if (!Character.isDigit(pin.charAt(i))) return "The PIN can only contain digits.";
        }
        boolean same = true, run = true;
        for (int i = 1; i < pin.length(); i++) {
            if (pin.charAt(i) != pin.charAt(0)) same = false;
            if (pin.charAt(i) - pin.charAt(i - 1) != 1) run = false;
        }
        if (same || run) return "The PIN is too easy to guess; avoid repeated or counting digits.";
        if (repeat != null && !repeat.equals(pin)) return "The two PINs do not match.";
        return null;
    }

    /** Why the user cannot be removed, or null. */
    public static String validateDelete(UserAccount u, long currentId, boolean lockOn, List<UserAccount> all) {
        if (u.id == currentId) return "You cannot remove yourself. Switch to another administrator first.";
        if (u.role == Role.ADMINISTRATOR && admins(all) == 1) return "This is the only administrator.";
        if (lockOn && u.role == Role.ADMINISTRATOR && u.hasPin && adminsWithPin(all) == 1) {
            return "This is the only administrator with a PIN while the app lock is on.";
        }
        return null;
    }

    /** Why the PIN cannot be removed, or null. */
    public static String validateRemovePin(UserAccount u, boolean lockOn, List<UserAccount> all) {
        if (!u.hasPin) return "This user has no PIN.";
        if (lockOn && u.role == Role.ADMINISTRATOR && adminsWithPin(all) == 1) {
            return "The app lock needs at least one administrator with a PIN. Turn the lock off first.";
        }
        return null;
    }

    /** Why the lock cannot be turned on, or null. */
    public static String validateLockOn(List<UserAccount> all) {
        if (adminsWithPin(all) == 0) return "Set a PIN for an administrator first, so someone can always unlock the app.";
        return null;
    }

    public static int admins(List<UserAccount> all) {
        int n = 0;
        for (UserAccount u : all) if (u.role == Role.ADMINISTRATOR) n++;
        return n;
    }

    public static int adminsWithPin(List<UserAccount> all) {
        int n = 0;
        for (UserAccount u : all) if (u.role == Role.ADMINISTRATOR && u.hasPin) n++;
        return n;
    }

    public static UserAccount find(List<UserAccount> all, long id) {
        for (UserAccount u : all) if (u.id == id) return u;
        return null;
    }

    /** The wait after {@code failures} wrong PINs in a row: none for the first few, then doubling. */
    public static long waitAfter(int failures) {
        if (failures < FREE_ATTEMPTS) return 0;
        int extra = Math.min(failures - FREE_ATTEMPTS, 10);
        return Math.min(FIRST_WAIT_MS << extra, MAX_WAIT_MS);
    }

    // ---- PIN hashing ----

    public static String hashPin(String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return SCHEME + "$" + ITERATIONS + "$" + hex(salt) + "$" + hex(derive(pin, salt, ITERATIONS));
    }

    public static boolean verifyPin(String pin, String stored) {
        if (pin == null || stored == null) return false;
        String[] p = stored.split("\\$");
        if (p.length != 4 || !SCHEME.equals(p[0])) return false;
        try {
            int iterations = Integer.parseInt(p[1]);
            byte[] expected = unhex(p[3]);
            return MessageDigest.isEqual(expected, derive(pin, unhex(p[2]), iterations));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static byte[] derive(String pin, byte[] salt, int iterations) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, iterations, 256);
            try {
                return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
            } finally {
                spec.clearPassword();
            }
        } catch (Exception e) {
            throw new IllegalStateException("PBKDF2 is not available", e);
        }
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder(b.length * 2);
        for (byte x : b) s.append(String.format("%02x", x & 0xff));
        return s.toString();
    }

    private static byte[] unhex(String s) {
        if (s.length() % 2 != 0) throw new IllegalArgumentException();
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return b;
    }
}
