package com.vgi.core;

import android.content.Context;

import com.vgi.core.database.BackupManager;
import com.vgi.data.repository.VgiRepository;

/**
 * Minimal manual dependency injection. Kept deliberately small so it can be swapped for
 * Dagger/Hilt (Java annotation processing) later without touching feature code.
 */
public final class ServiceLocator {
    private static VgiRepository repository;
    private static BackupManager backupManager;

    private ServiceLocator() { }

    public static synchronized VgiRepository repository(Context c) {
        if (repository == null) repository = new VgiRepository(c);
        return repository;
    }

    public static synchronized BackupManager backups(Context c) {
        if (backupManager == null) backupManager = new BackupManager(c);
        return backupManager;
    }
}
