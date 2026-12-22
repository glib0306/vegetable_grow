package com.vgi.feature.vegetables;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.vgi.core.ServiceLocator;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.VegetableSpecies;

import java.util.List;

public class VegetablesViewModel extends AndroidViewModel {
    private final VgiRepository repo;
    private final MutableLiveData<List<VegetableSpecies>> results = new MutableLiveData<>();
    private int generation;

    public VegetablesViewModel(@NonNull Application app) {
        super(app);
        repo = ServiceLocator.repository(app);
    }

    public LiveData<List<VegetableSpecies>> results() { return results; }

    public void search(String text) {
        final int g = ++generation;
        // Drop stale answers when the user types faster than queries return.
        repo.searchVegetables(text, list -> { if (g == generation) results.setValue(list); });
    }
}
