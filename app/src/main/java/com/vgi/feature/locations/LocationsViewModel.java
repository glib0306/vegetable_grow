package com.vgi.feature.locations;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.vgi.core.ServiceLocator;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.models.VegetableSpecies;

import java.util.List;

public class LocationsViewModel extends AndroidViewModel {
    private final VgiRepository repo;
    private final MutableLiveData<List<Location>> locations = new MutableLiveData<>();
    private final MutableLiveData<List<VegetableSpecies>> species = new MutableLiveData<>();
    private final MutableLiveData<String> message = new MutableLiveData<>();

    public LocationsViewModel(@NonNull Application app) {
        super(app);
        repo = ServiceLocator.repository(app);
    }

    public LiveData<List<Location>> locations() { return locations; }
    public LiveData<List<VegetableSpecies>> species() { return species; }
    public LiveData<String> message() { return message; }

    public void refresh() {
        repo.listLocations(locations::setValue);
        if (species.getValue() == null) repo.listVegetables(species::setValue);
    }

    public void add(Location l) {
        repo.addLocation(l, new VgiRepository.Callback<Long>() {
            @Override public void onResult(Long id) { refresh(); }
            @Override public void onError(Exception e) { message.setValue(e.getMessage()); }
        });
    }

    public void delete(long id) {
        repo.deleteLocation(id, ok -> refresh());
    }

    /** Creates a batch; expected harvest = planting day + average days to maturity. */
    public void plant(Location l, VegetableSpecies s, int count, int daysAgo, Long unitId, VgiRepository.Callback<Integer> done) {
        PlantingBatch b = new PlantingBatch();
        b.locationId = l.id;
        b.unitId = unitId;
        b.speciesId = s.id;
        b.plantCount = count;
        b.plantingEpochDay = Formats.todayEpochDay() - Math.max(0, daysAgo);
        b.expectedHarvestEpochDay = b.plantingEpochDay + s.averageDaysToMaturity();
        int remaining = (int) (b.expectedHarvestEpochDay - Formats.todayEpochDay());
        repo.addBatch(b, new VgiRepository.Callback<Long>() {
            @Override public void onResult(Long id) { done.onResult(remaining); }
            @Override public void onError(Exception e) { message.setValue(e.getMessage()); }
        });
    }
}
