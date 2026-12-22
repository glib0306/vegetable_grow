package com.vgi.core.database;

import android.app.job.JobParameters;
import android.app.job.JobService;

import com.vgi.core.ServiceLocator;
import com.vgi.data.repository.VgiRepository;

import java.io.File;

/**
 * FR-034 scheduled local backup. Android runs this job about once per chosen period, when the system
 * allows it; the backup itself runs on the repository's database thread so it never overlaps a query.
 */
public class BackupJobService extends JobService {

    @Override
    public boolean onStartJob(JobParameters params) {
        BackupManager backups = ServiceLocator.backups(this);
        ServiceLocator.repository(this).run(() -> backups.createBackup(true), new VgiRepository.Callback<File>() {
            @Override public void onResult(File value) { jobFinished(params, false); }
            @Override public void onError(Exception e) { jobFinished(params, true); }
        });
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}
