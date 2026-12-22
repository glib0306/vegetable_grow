package com.vgi.feature.dashboard;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.vgi.core.ServiceLocator;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.DashboardSummary;

public class DashboardViewModel extends AndroidViewModel {
    private final VgiRepository repo;
    private final MutableLiveData<DashboardSummary> summary = new MutableLiveData<>();

    public DashboardViewModel(@NonNull Application app) {
        super(app);
        repo = ServiceLocator.repository(app);
    }

    public LiveData<DashboardSummary> summary() { return summary; }

    public void refresh() {
        repo.loadDashboard(summary::setValue);
    }
}
