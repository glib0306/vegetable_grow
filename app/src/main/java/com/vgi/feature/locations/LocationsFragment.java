package com.vgi.feature.locations;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.R;
import com.vgi.core.utilities.Formats;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.LocationLevel;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.SpacingCalculator;

import java.util.ArrayList;
import java.util.List;

/** FR-002 universal environment management and planting batches. */
public class LocationsFragment extends Fragment implements LocationsAdapter.Listener {

    private LocationsViewModel vm;
    private LocationsAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_locations, container, false);
        vm = new ViewModelProvider(this).get(LocationsViewModel.class);
        adapter = new LocationsAdapter(this);
        RecyclerView list = root.findViewById(R.id.location_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);
        root.findViewById(R.id.fab_add_location).setOnClickListener(v -> showAddLocation(EnvironmentType.OUTDOOR_FARM));
        vm.locations().observe(getViewLifecycleOwner(), adapter::submit);
        vm.message().observe(getViewLifecycleOwner(), m -> {
            if (m != null) Snackbar.make(root, m, Snackbar.LENGTH_LONG).show();
        });
        vm.refresh();
        return root;
    }

    @Override
    public void onEnvironmentChosen(EnvironmentType type) {
        showAddLocation(type);
    }

    @Override
    public void onLocationClicked(Location location) {
        // Lists the location's batches so each can be opened, then the location actions.
        com.vgi.core.ServiceLocator.repository(requireContext()).loadLedger(
                new com.vgi.data.repository.VgiRepository.Callback<com.vgi.domain.models.FarmLedger>() {
                    @Override public void onResult(com.vgi.domain.models.FarmLedger ledger) {
                        if (!isAdded()) return;
                        java.util.List<com.vgi.domain.models.PlantingBatch> here = new ArrayList<>();
                        for (com.vgi.domain.models.PlantingBatch b : ledger.batches) {
                            if (b.locationId == location.id) here.add(b);
                        }
                        List<String> actions = new ArrayList<>();
                        List<Runnable> runs = new ArrayList<>();
                        com.vgi.MainActivity main = (com.vgi.MainActivity) requireActivity();
                        for (com.vgi.domain.models.PlantingBatch b : here) {
                            actions.add("Open batch: " + b.speciesName + " · " + b.plantCount + " plants"
                                    + (b.isActive() ? "" : " (closed)"));
                            runs.add(() -> main.push(com.vgi.feature.batch.BatchFragment.of(b.id), getString(R.string.title_batch)));
                        }
                        // FR-035: a read-only user can open everything but not plant or delete.
                        boolean edit = com.vgi.core.Session.canEdit();
                        if (edit) {
                            actions.add(getString(R.string.plant_batch));
                            runs.add(() -> showPlantBatch(location));
                        }
                        actions.add("Soil & fertilizer");
                        runs.add(() -> main.push(com.vgi.feature.soil.SoilFragment.of(location.id), getString(R.string.title_soil)));
                        actions.add("Pests & diseases");
                        runs.add(() -> main.push(com.vgi.feature.pests.PestsFragment.of(location.id), getString(R.string.title_pests)));
                        actions.add("Water & irrigation");
                        runs.add(() -> main.push(com.vgi.feature.water.WaterFragment.of(location.id), getString(R.string.title_water)));
                        actions.add("Environment readings");
                        runs.add(() -> main.push(com.vgi.feature.environment.EnvironmentFragment.of(location.id),
                                getString(R.string.title_environment)));
                        actions.add("Site details, units & history");
                        runs.add(() -> main.push(SiteFragment.of(location.id), location.name));
                        if (edit) {
                            actions.add(getString(R.string.delete));
                            runs.add(() -> confirmDelete(location));
                        }
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle(location.name)
                                .setItems(actions.toArray(new String[0]), (d, which) -> runs.get(which).run())
                                .show();
                    }
                });
    }

    private void showAddLocation(EnvironmentType preset) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_location, null);
        TextInputLayout nameLayout = form.findViewById(R.id.input_name_layout);
        TextInputLayout areaLayout = form.findViewById(R.id.input_area_layout);
        TextInputEditText name = form.findViewById(R.id.input_name);
        TextInputEditText area = form.findViewById(R.id.input_area);
        AutoCompleteTextView env = form.findViewById(R.id.input_environment);

        List<String> names = new ArrayList<>();
        for (EnvironmentType t : EnvironmentType.values()) names.add(t.getDisplayName());
        env.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        env.setText(preset.getDisplayName(), false);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.add_location)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = name.getText() == null ? "" : name.getText().toString().trim();
            double a = Formats.parse(area.getText());
            nameLayout.setError(n.isEmpty() ? getString(R.string.error_required) : null);
            boolean areaOk = !Double.isNaN(a) && a > 0;
            areaLayout.setError(areaOk ? null : getString(R.string.error_number));
            if (n.isEmpty() || !areaOk) return;
            if (Formats.imperial(requireContext())) a = a / Formats.SQFT_PER_M2;
            EnvironmentType type = EnvironmentType.values()[Math.max(0, names.indexOf(env.getText().toString()))];
            vm.add(new Location(n, type, LocationLevel.CULTIVATION_SITE, a));
            dialog.dismiss();
        }));
        if (Formats.imperial(requireContext())) areaLayout.setHint("Growing area (ft²)");
        dialog.show();
    }

    private void showPlantBatch(Location location) {
        List<VegetableSpecies> all = vm.species().getValue();
        if (all == null || all.isEmpty()) return;
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_batch, null);
        AutoCompleteTextView speciesView = form.findViewById(R.id.input_species);
        TextView suggestion = form.findViewById(R.id.suggestion);
        TextInputLayout countLayout = form.findViewById(R.id.input_count_layout);
        TextInputEditText count = form.findViewById(R.id.input_count);
        TextInputEditText daysAgo = form.findViewById(R.id.input_days_ago);

        List<String> names = new ArrayList<>();
        for (VegetableSpecies s : all) names.add(s.commonName);
        speciesView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        final VegetableSpecies[] chosen = {null};
        speciesView.setOnItemClickListener((p, v, pos, id) -> {
            VegetableSpecies s = all.get(names.indexOf((String) p.getItemAtPosition(pos)));
            chosen[0] = s;
            int n = suggestedPlants(location, s);
            suggestion.setText(getString(R.string.batch_suggestion, location.areaM2, s.inRowSpacingCm, s.rowSpacingCm, n));
            count.setText(String.valueOf(Math.max(1, n)));
            // FR-015: warn when the same plant family grew in this soil recently.
            com.vgi.core.ServiceLocator.repository(requireContext()).rotationWarning(location.id, s,
                    new com.vgi.data.repository.VgiRepository.Callback<String>() {
                        @Override public void onResult(String warning) {
                            if (warning != null && chosen[0] == s) suggestion.append("\n\n⚠ " + warning);
                        }
                    });
        });

        // FR-007/FR-011: the batch can be placed in one of the location's growing units.
        Long[] unit = {null};
        com.vgi.core.ServiceLocator.repository(requireContext()).loadSite(location.id,
                new com.vgi.data.repository.VgiRepository.Callback<com.vgi.domain.models.SiteOverview>() {
                    @Override public void onResult(com.vgi.domain.models.SiteOverview o) {
                        if (o == null || o.units.isEmpty() || !isAdded()) return;
                        List<String> names = new ArrayList<>();
                        names.add("Whole location");
                        for (com.vgi.domain.models.GrowingUnit u : o.units) names.add(u.name + " · " + u.kind.label);
                        AutoCompleteTextView pick = form.findViewById(R.id.input_unit);
                        pick.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
                        pick.setText(names.get(0), false);
                        pick.setOnItemClickListener((p, v, pos, id) -> unit[0] = pos == 0 ? null : o.units.get(pos - 1).id);
                        form.findViewById(R.id.input_unit_layout).setVisibility(View.VISIBLE);
                    }
                });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.plant_batch) + " · " + location.name)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double c = Formats.parse(count.getText());
            double ago = Formats.parse(daysAgo.getText());
            boolean ok = chosen[0] != null && !Double.isNaN(c) && c >= 1;
            countLayout.setError(ok ? null : getString(R.string.error_number));
            if (!ok) return;
            vm.plant(location, chosen[0], (int) c, Double.isNaN(ago) ? 0 : (int) ago, unit[0], days -> {
                if (getView() != null) {
                    Snackbar.make(getView(), getString(R.string.batch_saved, Math.max(0, days)), Snackbar.LENGTH_LONG).show();
                }
            });
            dialog.dismiss();
        }));
        dialog.show();
    }

    /** Space Optimization Engine: plants that fit the location, keeping 15% for access in open plots. */
    static int suggestedPlants(Location l, VegetableSpecies s) {
        if (l.areaM2 <= 0 || s.inRowSpacingCm <= 0 || s.rowSpacingCm <= 0) return 1;
        double access = l.environment.isContainerBased() || l.environment.isSoilless() ? 0.0 : 0.15;
        int bySpacing = SpacingCalculator.plantsForArea(l.areaM2, access, s.inRowSpacingCm, s.rowSpacingCm,
                SpacingCalculator.Layout.RECTANGULAR);
        return Math.max(1, bySpacing);
    }

    private void confirmDelete(Location location) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(getString(R.string.delete_location_confirm, location.name))
                .setPositiveButton(R.string.delete, (d, w) -> vm.delete(location.id))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
