package com.vgi.core.database;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.os.Build;

import com.vgi.core.utilities.Formats;

/** Turns the scheduled backup (FR-034) on or off. The choice is kept in the app's preferences. */
public final class BackupScheduler {
    private BackupScheduler() { }

    public static final String PREF = "auto_backup";
    public static final String OFF = "OFF", DAILY = "DAILY", WEEKLY = "WEEKLY";
    static final int JOB_ID = 4101;

    public static String mode(Context c) {
        return Formats.prefs(c).getString(PREF, OFF);
    }

    public static void set(Context c, String mode) {
        Formats.prefs(c).edit().putString(PREF, mode).apply();
        apply(c);
    }

    /** Schedules or cancels the job to match the saved choice. */
    public static void apply(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        String mode = mode(c);
        if (OFF.equals(mode)) {
            js.cancel(JOB_ID);
            return;
        }
        long period = (WEEKLY.equals(mode) ? 7 : 1) * 24L * 60 * 60 * 1000;
        JobInfo.Builder b = new JobInfo.Builder(JOB_ID, new ComponentName(c, BackupJobService.class))
                .setPeriodic(period)
                .setPersisted(true);
        if (Build.VERSION.SDK_INT >= 26) b.setRequiresBatteryNotLow(true).setRequiresStorageNotLow(true);
        js.schedule(b.build());
    }
}
