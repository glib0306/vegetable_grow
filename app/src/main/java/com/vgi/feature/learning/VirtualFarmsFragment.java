package com.vgi.feature.learning;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.learning.FarmGame;
import com.vgi.domain.learning.VirtualFarm;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.VegetableSpecies;

import java.util.ArrayList;
import java.util.List;

/** FR-031 the user's virtual farms, and starting a new one. */
public class VirtualFarmsFragment extends Fragment {

    private NestedScrollView root;
    private VgiRepository repo;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = LearnViews.screen(requireContext());
        repo = ServiceLocator.repository(requireContext());
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        repo.listFarmGames(new VgiRepository.Callback<List<FarmGame>>() {
            @Override public void onResult(List<FarmGame> games) { if (root != null) bind(games); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void bind(List<FarmGame> games) {
        LinearLayout col = LearnViews.column(root);
        col.removeAllViews();

        LinearLayout intro = LearnViews.card(col);
        LearnViews.title(intro, "Virtual Farming", R.drawable.ic_chart);
        LearnViews.caption(intro, "Grow one crop on a virtual plot, day by day: water, feed, scout for pests, treat them "
                + "and harvest at the right time. Crop development uses the same degree-day model as Growth "
                + "Simulation; water, nutrients and pests follow simple teaching rules. It is a game, not a forecast, "
                + "and money is in game credits.");
        LearnViews.button(intro, "Start a new farm", true, v -> showNew());

        LinearLayout list = LearnViews.card(col);
        LearnViews.title(list, "Your Farms", R.drawable.ic_grid);
        if (games.isEmpty()) LearnViews.caption(list, "No virtual farm yet.");
        for (FarmGame g : games) {
            String value = g.status == VirtualFarm.Status.GROWING ? "Day " + g.day
                    : g.score != null ? g.score + "/100" : "";
            String state = g.status == VirtualFarm.Status.GROWING ? "growing"
                    : g.status == VirtualFarm.Status.HARVESTED ? "harvested" : "crop lost";
            View row = Ui.row(list, R.drawable.ic_leaf, g.status == VirtualFarm.Status.FAILED ? R.drawable.bg_tile_red
                            : g.status == VirtualFarm.Status.HARVESTED ? R.drawable.bg_tile_gold : R.drawable.bg_tile_green,
                    g.cropName, g.environment.getDisplayName() + " · " + Formats.compact(g.areaM2, 1) + " m² · "
                            + Formats.compact(g.meanTempC, 1) + " °C · " + state, value);
            row.setOnClickListener(v -> ((MainActivity) requireActivity()).push(VirtualFarmFragment.of(g.id), g.cropName));
            row.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(requireContext())
                        .setMessage("Delete this virtual " + g.cropName + " farm?")
                        .setPositiveButton(R.string.delete, (d, w) -> repo.deleteFarmGame(g.id, new VgiRepository.Callback<Boolean>() {
                            @Override public void onResult(Boolean value) { toast("Farm deleted."); onResume(); }
                            @Override public void onError(Exception e) { toast(e.getMessage()); }
                        }))
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            });
        }
        if (!games.isEmpty()) LearnViews.caption(list, "Tap a farm to play it; long-press to delete it. Farms are kept for each user.");
    }

    private void showNew() {
        repo.listVegetables(new VgiRepository.Callback<List<VegetableSpecies>>() {
            @Override public void onResult(List<VegetableSpecies> crops) { if (root != null) showNew(crops); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void showNew(List<VegetableSpecies> crops) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_farm_game, null);
        List<String> cropNames = new ArrayList<>();
        int[] crop = {0};
        for (int i = 0; i < crops.size(); i++) {
            cropNames.add(crops.get(i).commonName);
            if ("Lettuce".equals(crops.get(i).commonName)) crop[0] = i;
        }
        AutoCompleteTextView cropView = form.findViewById(R.id.fg_crop);
        cropView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, cropNames));
        EnvironmentType[] envs = EnvironmentType.values();
        List<String> envNames = new ArrayList<>();
        for (EnvironmentType e : envs) envNames.add(e.getDisplayName());
        int[] env = {EnvironmentType.OUTDOOR_FARM.ordinal()};
        AutoCompleteTextView envView = form.findViewById(R.id.fg_env);
        envView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, envNames));
        envView.setText(envNames.get(env[0]), false);

        EditText area = form.findViewById(R.id.fg_area), temp = form.findViewById(R.id.fg_temp),
                price = form.findViewById(R.id.fg_price);
        TextView hint = form.findViewById(R.id.fg_hint);
        Runnable fillCrop = () -> {
            VegetableSpecies s = crops.get(crop[0]);
            cropView.setText(cropNames.get(crop[0]), false);
            Ui.setNumber(temp, Math.round((s.tempOptLowC + s.tempOptHighC) / 2));
            hint.setText(s.commonName + " grows best at " + Formats.compact(s.tempOptLowC, 0) + "–"
                    + Formats.compact(s.tempOptHighC, 0) + " °C and stops below " + Formats.compact(s.tempMinC, 0)
                    + " °C. Try other temperatures to see what changes. Credits are game money.");
        };
        cropView.setOnItemClickListener((p, v, pos, id) -> { crop[0] = pos; fillCrop.run(); });
        envView.setOnItemClickListener((p, v, pos, id) -> env[0] = pos);
        Ui.setNumber(area, 10);
        Ui.setNumber(price, 2);
        fillCrop.run();

        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("New virtual farm")
                .setView(form)
                .setPositiveButton("Start", null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        Object[] map = {"area", R.id.fg_area_layout, "temperature", R.id.fg_temp_layout, "price", R.id.fg_price_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            FarmGame g = new FarmGame();
            g.speciesId = crops.get(crop[0]).id;
            g.environment = envs[env[0]];
            g.areaM2 = Formats.parse(area.getText());
            g.meanTempC = Formats.parse(temp.getText());
            g.pricePerKg = Formats.parse(price.getText());
            String err = VirtualFarm.validate(g.areaM2, g.meanTempC, g.pricePerKg);
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.createFarmGame(g, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long id) {
                    d.dismiss();
                    ((MainActivity) requireActivity()).push(VirtualFarmFragment.of(id), crops.get(crop[0]).commonName);
                }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), map); }
            });
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
