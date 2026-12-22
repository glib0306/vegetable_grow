package com.vgi.core;

import android.content.Context;
import android.content.SharedPreferences;

import com.vgi.core.utilities.Formats;
import com.vgi.domain.usecases.AccessRules;

/**
 * FR-035 who is using the app and whether the app lock is open. The chosen user and the lock
 * setting are kept in the app's preferences; whether the lock is open is kept only in memory,
 * so a restarted app is locked again.
 */
public final class Session {
    private static final String CURRENT = "current_user";
    private static final String LOCK = "app_lock";
    private static final String FAILURES = "pin_failures";
    private static final String WAIT_UNTIL = "pin_wait_until";

    private static boolean unlocked;
    private static volatile boolean canEdit = true;
    private static long backgroundAt;

    private Session() { }

    private static SharedPreferences p(Context c) { return Formats.prefs(c); }

    public static long currentId(Context c) { return p(c).getLong(CURRENT, 0); }

    public static void setCurrent(Context c, long id) { p(c).edit().putLong(CURRENT, id).apply(); }

    /** Whether the current user may change records; kept up to date by the repository. */
    public static boolean canEdit() { return canEdit; }

    public static void setCanEdit(boolean on) { canEdit = on; }

    public static boolean lockOn(Context c) { return p(c).getBoolean(LOCK, false); }

    public static void setLockOn(Context c, boolean on) { p(c).edit().putBoolean(LOCK, on).apply(); }

    /** True when the lock screen must be shown before the app can be used. */
    public static synchronized boolean needsUnlock(Context c) {
        if (!lockOn(c)) return false;
        if (unlocked && backgroundAt > 0 && System.currentTimeMillis() - backgroundAt > AccessRules.RELOCK_AFTER_MS) {
            unlocked = false;
        }
        return !unlocked;
    }

    public static synchronized void unlock() {
        unlocked = true;
        backgroundAt = 0;
    }

    public static synchronized void lockNow() { unlocked = false; }

    public static synchronized void markBackground() {
        if (unlocked) backgroundAt = System.currentTimeMillis();
    }

    public static synchronized void markForeground() { backgroundAt = 0; }

    // ---- Wrong PINs, kept across restarts so killing the app does not reset the wait ----

    public static long waitRemaining(Context c) {
        return Math.max(0, p(c).getLong(WAIT_UNTIL, 0) - System.currentTimeMillis());
    }

    public static void recordFailure(Context c) {
        int failures = p(c).getInt(FAILURES, 0) + 1;
        long wait = AccessRules.waitAfter(failures);
        p(c).edit().putInt(FAILURES, failures)
                .putLong(WAIT_UNTIL, wait > 0 ? System.currentTimeMillis() + wait : 0).apply();
    }

    public static void clearFailures(Context c) {
        p(c).edit().remove(FAILURES).remove(WAIT_UNTIL).apply();
    }
}
