package com.vgi.feature.batch;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.LineChartView;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.BatchDetail;
import com.vgi.domain.models.GrowthObservation;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.CropProgress;
import com.vgi.domain.usecases.ObservationRules;
import com.vgi.domain.usecases.YieldEstimate;
import com.vgi.feature.harvest.HarvestFragment;

import java.util.ArrayList;
import java.util.List;

import static com.vgi.core.utilities.Formats.number;

/** One planting batch: progress, yield against the estimate, and FR-017 growth observations. */
public class BatchFragment extends Fragment {

    private static final String ARG_BATCH = "batch";
    private static final String[] HEALTH = {"Not assessed", "1 · Very poor", "2 · Poor", "3 · Fair", "4 · Good", "5 · Excellent"};
    private static final String[] METRICS = {"Height", "Leaves", "Stem", "Flowers", "Fruits", "Health"};
    private static final String[] UNITS = {"cm", "leaves", "mm", "flowers", "fruits", "score 1–5"};

    private View root;
    private VgiRepository repo;
    private long batchId;
    private BatchDetail detail;
    private int metric;

    // FR-017 growth photos.
    private androidx.activity.result.ActivityResultLauncher<android.net.Uri> takePhoto;
    private androidx.activity.result.ActivityResultLauncher<String[]> pickPhoto;
    private androidx.activity.result.ActivityResultLauncher<String> cameraPermission;
    private android.net.Uri cameraUri;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        takePhoto = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
                ok -> {
                    if (Boolean.TRUE.equals(ok) && cameraUri != null) askCaption(cameraUri);
                    else toast("No photo was taken.");
                });
        pickPhoto = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                uri -> { if (uri != null) askCaption(uri); });
        cameraPermission = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) launchCamera();
                    else toast("Camera access was not allowed. Use From phone to add a picture instead.");
                });
        if (savedInstanceState != null) cameraUri = savedInstanceState.getParcelable("camera_uri");
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        if (cameraUri != null) out.putParcelable("camera_uri", cameraUri);
    }

    private void takePhoto() {
        if (ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.CAMERA)
                == android.content.pm.PackageManager.PERMISSION_GRANTED) launchCamera();
        else cameraPermission.launch(android.Manifest.permission.CAMERA);
    }

    private void launchCamera() {
        if (new android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                .resolveActivity(requireContext().getPackageManager()) == null) {
            toast("No camera app is installed on this device. Use From phone to add a picture instead.");
            return;
        }
        java.io.File target = com.vgi.core.export.PhotoStore.cameraTarget(requireContext());
        cameraUri = androidx.core.content.FileProvider.getUriForFile(requireContext(),
                requireContext().getPackageName() + ".reports", target);
        try {
            takePhoto.launch(cameraUri);
        } catch (android.content.ActivityNotFoundException e) {
            toast("No camera app is available. Use From phone to add a picture instead.");
        }
    }

    private void askCaption(android.net.Uri source) {
        if (!isAdded()) return;
        android.widget.EditText note = new android.widget.EditText(requireContext());
        note.setHint("Note (optional), e.g. first flowers");
        note.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int pad = Ui.dp(requireContext(), 20);
        android.widget.FrameLayout box = new android.widget.FrameLayout(requireContext());
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(note);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Save photo")
                .setView(box)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String caption = note.getText() == null ? null : note.getText().toString();
                    repo.addPhoto(batchId, source, caption, new VgiRepository.Callback<Long>() {
                        @Override public void onResult(Long id) {
                            if (!isAdded()) return;
                            com.vgi.core.export.PhotoStore.delete(requireContext(), "camera.tmp");
                            toast("Photo saved.");
                            loadPhotos();
                        }
                        @Override public void onError(Exception e) { toast("The photo was not saved: " + e.getMessage()); }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void loadPhotos() {
        repo.listPhotos(batchId, new VgiRepository.Callback<List<com.vgi.domain.models.GrowthPhoto>>() {
            @Override public void onResult(List<com.vgi.domain.models.GrowthPhoto> photos) {
                if (root != null) bindPhotos(photos);
            }
        });
    }

    private void bindPhotos(List<com.vgi.domain.models.GrowthPhoto> photos) {
        LinearLayout strip = root.findViewById(R.id.b_photos);
        strip.removeAllViews();
        root.findViewById(R.id.b_photos_empty).setVisibility(photos.isEmpty() ? View.VISIBLE : View.GONE);
        int side = Ui.dp(requireContext(), 96);
        for (com.vgi.domain.models.GrowthPhoto p : photos) {
            LinearLayout cell = new LinearLayout(requireContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            ImageView img = new ImageView(requireContext());
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setImageBitmap(com.vgi.core.export.PhotoStore.thumbnail(requireContext(), p.fileName, side));
            img.setContentDescription("Photo of " + Formats.date(p.day));
            cell.addView(img, new LinearLayout.LayoutParams(side, side));
            TextView date = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
            date.setText(Formats.date(p.day));
            cell.addView(date);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(side, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(Ui.dp(requireContext(), 8));
            cell.setOnClickListener(v -> showPhoto(p));
            cell.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(requireContext())
                        .setMessage("Delete the photo of " + Formats.date(p.day) + "?")
                        .setPositiveButton(R.string.delete, (d, w) -> repo.deletePhoto(p.id, new VgiRepository.Callback<Boolean>() {
                            @Override public void onResult(Boolean value) { toast("Photo deleted."); loadPhotos(); }
                            @Override public void onError(Exception e) { toast(e.getMessage()); }
                        }))
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            });
            strip.addView(cell, lp);
        }
    }

    private void showPhoto(com.vgi.domain.models.GrowthPhoto p) {
        ImageView img = new ImageView(requireContext());
        img.setAdjustViewBounds(true);
        img.setImageBitmap(com.vgi.core.export.PhotoStore.thumbnail(requireContext(), p.fileName, 1200));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(Formats.date(p.day) + (p.caption == null ? "" : " · " + p.caption))
                .setView(img)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    public static BatchFragment of(long batchId) {
        BatchFragment f = new BatchFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_BATCH, batchId);
        f.setArguments(b);
        return f;
    }

    private MainActivity main() { return (MainActivity) requireActivity(); }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_batch, container, false);
        repo = ServiceLocator.repository(requireContext());
        batchId = requireArguments().getLong(ARG_BATCH);
        root.findViewById(R.id.b_add_obs).setOnClickListener(v -> showObservation());
        root.findViewById(R.id.b_harvest).setOnClickListener(v ->
                main().push(HarvestFragment.of(batchId), getString(R.string.title_harvest)));
        root.findViewById(R.id.b_close).setOnClickListener(v -> toggleClosed());
        root.findViewById(R.id.b_photo_take).setOnClickListener(v -> takePhoto());
        root.findViewById(R.id.b_photo_pick).setOnClickListener(v -> pickPhoto.launch(new String[]{"image/*"}));

        ChipGroup chips = root.findViewById(R.id.b_metric);
        for (int i = 0; i < METRICS.length; i++) {
            Chip c = Ui.chip(requireContext(), METRICS[i]);
            int index = i;
            c.setOnCheckedChangeListener((b, checked) -> {
                if (checked) { metric = index; bindChart(); }
            });
            chips.addView(c);
            if (i == 0) c.setChecked(true);
        }
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        load(); // also refreshes after returning from Harvest & Sales
        loadPhotos();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadBatch(batchId, new VgiRepository.Callback<BatchDetail>() {
            @Override public void onResult(BatchDetail value) {
                detail = value;
                if (root != null) bind();
            }
            @Override public void onError(Exception e) {
                toast(e.getMessage());
                if (isAdded()) requireActivity().getSupportFragmentManager().popBackStack();
            }
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    private static String kg(double v) {
        return number(v, Math.abs(v) < 10 && v != Math.rint(v) ? 2 : (v == Math.rint(v) ? 0 : 1)) + " kg";
    }

    private static String stageLabel(String name) {
        try {
            return CropProgress.label(CropProgress.Stage.valueOf(name));
        } catch (Exception e) {
            return name;
        }
    }

    // ------------------------------------------------------------------ display

    private void bind() {
        root.findViewById(R.id.b_content).setVisibility(View.VISIBLE);
        PlantingBatch b = detail.batch;
        VegetableSpecies s = detail.species;
        String status = b.isActive() ? "Growing" : "HARVESTED".equals(b.status) ? "Harvested" : "Closed";
        if (s != null) {
            Ui.bindCropHeader(root.findViewById(R.id.crop_header), s, new String[]{status, b.locationName}, null);
        }

        long today = Formats.todayEpochDay();
        double f = CropProgress.fraction(b.plantingEpochDay, b.expectedHarvestEpochDay, today);
        CropProgress.Stage expected = CropProgress.stage(f);
        GrowthObservation last = detail.observations.isEmpty() ? null
                : detail.observations.get(detail.observations.size() - 1);
        TextView stage = root.findViewById(R.id.b_stage);
        stage.setText(last != null ? stageLabel(last.stage) : CropProgress.label(expected) + " (expected)");
        ((LinearProgressIndicator) root.findViewById(R.id.b_progress)).setProgressCompat((int) Math.round(f * 100), false);

        LinearLayout facts = root.findViewById(R.id.b_facts);
        facts.removeAllViews();
        long age = today - b.plantingEpochDay, left = b.expectedHarvestEpochDay - today;
        Ui.kv(facts, R.drawable.ic_calendar, "Planted", Formats.date(b.plantingEpochDay) + " · day " + age);
        Ui.kv(facts, R.drawable.ic_leaf, "Expected harvest", Formats.date(b.expectedHarvestEpochDay)
                + (b.isActive() ? (left > 0 ? " · in " + left + " d" : left == 0 ? " · today" : " · " + (-left) + " d late") : ""));
        Ui.kv(facts, R.drawable.ic_grid, "Plants", String.valueOf(b.plantCount));
        Ui.kv(facts, R.drawable.ic_trend, "Expected stage now", CropProgress.label(expected));
        if (last != null) Ui.kv(facts, R.drawable.ic_check, "Last observed", Formats.date(last.epochDay));

        ((TextView) root.findViewById(R.id.b_close)).setText(b.isActive() ? "Close\nBatch" : "Reopen\nBatch");
        root.findViewById(R.id.b_add_obs).setAlpha(b.isActive() ? 1f : 0.5f);
        root.findViewById(R.id.b_harvest).setAlpha(b.isActive() ? 1f : 0.5f);

        bindYield();
        bindChart();
        bindObservations();
    }

    private void bindYield() {
        PlantingBatch b = detail.batch;
        VegetableSpecies s = detail.species;
        LinearLayout y = root.findViewById(R.id.b_yield);
        y.removeAllViews();
        double[] range = s == null ? null
                : YieldEstimate.rangeKg(b.plantCount, s.inRowSpacingCm, s.rowSpacingCm, s.yieldKgPerM2Min, s.yieldKgPerM2Max);
        Ui.kv(y, R.drawable.ic_chart, "Expected (dataset)", range == null ? "–"
                : number(range[0], 1) + "–" + number(range[1], 1) + " kg");
        Ui.kv(y, R.drawable.ic_leaf, "Harvested so far", kg(b.harvestedKg));
        Ui.kv(y, R.drawable.ic_grid, "Yield per plant", b.plantCount > 0 && b.harvestedKg > 0
                ? number(b.harvestedKg / b.plantCount, 3) + " kg" : "–");
        Ui.kv(y, R.drawable.ic_coins, "Sold / unsold", kg(b.soldKg) + " / " + kg(b.availableKg()));
        double p = YieldEstimate.progressToLowEstimate(b.harvestedKg, range);
        if (!Double.isNaN(p) && b.harvestedKg > 0) {
            Ui.kv(y, R.drawable.ic_trend, "Against low estimate", number(p * 100, 0) + " %");
        }
        if (range != null) {
            // FR-028: adjust the dataset estimate with this batch's records.
            int health = -1;
            for (GrowthObservation o : detail.observations) if (o.healthScore >= 1) health = o.healthScore;
            YieldEstimate.Forecast f = YieldEstimate.forecast(b.plantCount, s, detail.locationAreaM2, health,
                    detail.airTemps, detail.pastKgPerPlant);
            StringBuilder why = new StringBuilder("Dataset estimate = plants × area per plant at " + number(s.inRowSpacingCm, 0)
                    + " × " + number(s.rowSpacingCm, 0) + " cm × typical yield per m².");
            if (f.adjusted != null && !f.factors.isEmpty()) {
                Ui.kv(y, R.drawable.ic_chart, "Adjusted for your records", number(f.adjusted[0], 1) + "–" + number(f.adjusted[1], 1) + " kg");
                for (YieldEstimate.Factor x : f.factors) {
                    why.append(" ").append(x.name).append(" × ").append(number(x.multiplier, 2)).append(": ").append(x.reason).append(".");
                }
            } else {
                why.append(" No adjustment: no crowding, poor health score or temperatures outside the crop's range recorded.");
            }
            if (f.historyBatches > 0) {
                Ui.kv(y, R.drawable.ic_calendar, "Your past batches", number(f.historyKgPerPlant, 3) + " kg/plant (" + f.historyBatches + ")");
                if (f.combined != null) {
                    Ui.kv(y, R.drawable.ic_trend, "Forecast with history", number(f.combined[0], 1) + "–" + number(f.combined[1], 1) + " kg");
                    why.append(" The forecast averages the adjusted estimate with your own past yield per plant for this crop.");
                } else {
                    why.append(" One earlier batch of this crop is on record; two or more are needed before it is blended in.");
                }
            }
            why.append(" A rule-based estimate, not a calibrated model.");
            TextView note = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
            note.setText(why);
            note.setPadding(0, Ui.dp(requireContext(), 4), 0, 0);
            y.addView(note);
        }
    }

    private static double value(GrowthObservation o, int metric) {
        switch (metric) {
            case 0: return o.heightCm;
            case 1: return o.leafCount < 0 ? Double.NaN : o.leafCount;
            case 2: return o.stemDiameterMm;
            case 3: return o.flowerCount < 0 ? Double.NaN : o.flowerCount;
            case 4: return o.fruitCount < 0 ? Double.NaN : o.fruitCount;
            default: return o.healthScore < 1 ? Double.NaN : o.healthScore;
        }
    }

    private void bindChart() {
        if (root == null || detail == null) return;
        List<long[]> pts = new ArrayList<>();
        List<Float> vals = new ArrayList<>();
        for (GrowthObservation o : detail.observations) {
            double v = value(o, metric);
            if (Double.isNaN(v)) continue;
            pts.add(new long[]{o.epochDay - detail.batch.plantingEpochDay});
            vals.add((float) v);
        }
        LineChartView chart = root.findViewById(R.id.b_chart);
        TextView empty = root.findViewById(R.id.b_chart_empty);
        if (vals.isEmpty()) {
            chart.setVisibility(View.GONE);
            empty.setVisibility(View.VISIBLE);
            empty.setText("No " + METRICS[metric].toLowerCase(java.util.Locale.ROOT)
                    + " measurements yet. Add an observation to start the chart.");
            return;
        }
        long[] days = new long[vals.size()];
        float[] v = new float[vals.size()];
        for (int i = 0; i < v.length; i++) { days[i] = pts.get(i)[0]; v[i] = vals.get(i); }
        chart.setVisibility(View.VISIBLE);
        empty.setVisibility(View.GONE);
        chart.setData(days, v, UNITS[metric]);
    }

    private void bindObservations() {
        LinearLayout list = root.findViewById(R.id.b_obs);
        list.removeAllViews();
        if (detail.observations.isEmpty()) {
            TextView t = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
            t.setText("No observations yet.");
            list.addView(t);
            return;
        }
        for (int i = detail.observations.size() - 1; i >= 0; i--) {
            GrowthObservation o = detail.observations.get(i);
            List<String> parts = new ArrayList<>();
            if (!Double.isNaN(o.heightCm)) parts.add(number(o.heightCm, 1) + " cm tall");
            if (o.leafCount >= 0) parts.add(o.leafCount + " leaves");
            if (!Double.isNaN(o.stemDiameterMm)) parts.add("stem " + number(o.stemDiameterMm, 1) + " mm");
            if (o.flowerCount >= 0) parts.add(o.flowerCount + " flowers");
            if (o.fruitCount >= 0) parts.add(o.fruitCount + " fruits");
            if (o.healthScore >= 1) parts.add("health " + o.healthScore + "/5");
            if (o.notes != null) parts.add(o.notes);
            String sub = Formats.date(o.epochDay) + " · day " + (o.epochDay - detail.batch.plantingEpochDay)
                    + (parts.isEmpty() ? "" : " · " + android.text.TextUtils.join(", ", parts));

            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_ledger_row, list, false);
            ImageView icon = row.findViewById(R.id.row_icon);
            icon.setImageResource(R.drawable.ic_leaf);
            icon.setBackgroundResource(o.healthScore >= 1 && o.healthScore <= 2 ? R.drawable.bg_tile_red : R.drawable.bg_tile_green);
            ((TextView) row.findViewById(R.id.row_title)).setText(stageLabel(o.stage));
            TextView subView = row.findViewById(R.id.row_subtitle);
            subView.setMaxLines(4);
            subView.setText(sub);
            row.findViewById(R.id.row_value).setVisibility(View.GONE);
            row.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(requireContext())
                        .setMessage("Delete this observation?")
                        .setPositiveButton(R.string.delete, (d, w) -> repo.deleteObservation(o.id,
                                new VgiRepository.Callback<Boolean>() {
                                    @Override public void onResult(Boolean r) { toast("Deleted."); load(); }
                                    @Override public void onError(Exception e) { toast(e.getMessage()); }
                                }))
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                return true;
            });
            list.addView(row);
        }
    }

    // ------------------------------------------------------------------ actions

    private void toggleClosed() {
        if (detail == null) return;
        boolean active = detail.batch.isActive();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(active ? "Close this batch?" : "Reopen this batch?")
                .setMessage(active
                        ? "Use this when the crop ended without a final harvest record, for example it failed or was removed. "
                          + "It leaves the Home lists. Records are kept and you can reopen it."
                        : "The batch becomes active again and returns to the Home lists.")
                .setPositiveButton(active ? "Close batch" : "Reopen", (d, w) -> repo.setBatchActive(batchId, !active,
                        new VgiRepository.Callback<Boolean>() {
                            @Override public void onResult(Boolean r) { toast(active ? "Batch closed." : "Batch reopened."); load(); }
                            @Override public void onError(Exception e) { toast(e.getMessage()); }
                        }))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static double optDouble(TextInputEditText e) {
        return Formats.parse(e.getText());
    }

    private static int optInt(TextInputEditText e) {
        double v = Formats.parse(e.getText());
        return Double.isNaN(v) ? -1 : (int) Math.round(v);
    }

    /** Puts the message under the field it is about; other messages go to the top of the form. */
    private static void showObsError(View form, @Nullable String msg) {
        int[] layouts = {R.id.o_date_layout, R.id.o_height_layout, R.id.o_stem_layout, R.id.o_leaves_layout,
                R.id.o_health_layout, R.id.o_stage_layout};
        for (int id : layouts) ((TextInputLayout) form.findViewById(id)).setError(null);
        TextView top = form.findViewById(R.id.o_error);
        top.setVisibility(View.GONE);
        if (msg == null) return;
        String m = msg.toLowerCase(java.util.Locale.ROOT);
        int target = m.contains("date") ? R.id.o_date_layout : m.contains("height") ? R.id.o_height_layout
                : m.contains("stem") ? R.id.o_stem_layout : m.contains("count") ? R.id.o_leaves_layout
                : m.contains("health") ? R.id.o_health_layout : m.contains("stage") ? R.id.o_stage_layout : 0;
        if (target != 0) {
            TextInputLayout l = form.findViewById(target);
            l.setError(msg);
            l.requestFocus();
            form.post(() -> form.scrollTo(0, Math.max(0, l.getTop() - 40)));
        } else {
            top.setText(msg);
            top.setVisibility(View.VISIBLE);
            form.scrollTo(0, 0);
        }
    }

    private void showObservation() {
        if (detail == null) return;
        if (!detail.batch.isActive()) {
            toast("This batch is closed. Reopen it to add observations.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_observation, null);
        AutoCompleteTextView stage = form.findViewById(R.id.o_stage), health = form.findViewById(R.id.o_health);
        TextInputLayout dateL = form.findViewById(R.id.o_date_layout);
        TextInputEditText date = form.findViewById(R.id.o_date), height = form.findViewById(R.id.o_height),
                stem = form.findViewById(R.id.o_stem), leaves = form.findViewById(R.id.o_leaves),
                flowers = form.findViewById(R.id.o_flowers), fruits = form.findViewById(R.id.o_fruits),
                notes = form.findViewById(R.id.o_notes);

        CropProgress.Stage[] stages = CropProgress.Stage.values();
        List<String> stageLabels = new ArrayList<>();
        for (CropProgress.Stage st : stages) stageLabels.add(CropProgress.label(st));
        stage.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, stageLabels));
        // Start from the last recorded stage, or the stage expected from the dates.
        GrowthObservation last = detail.observations.isEmpty() ? null : detail.observations.get(detail.observations.size() - 1);
        CropProgress.Stage start = CropProgress.stage(CropProgress.fraction(detail.batch.plantingEpochDay,
                detail.batch.expectedHarvestEpochDay, Formats.todayEpochDay()));
        if (last != null) {
            try { start = CropProgress.Stage.valueOf(last.stage); } catch (Exception ignored) { }
        }
        int[] stageIndex = {start.ordinal()};
        stage.setText(stageLabels.get(stageIndex[0]), false);
        stage.setOnItemClickListener((p, v, pos, id) -> stageIndex[0] = pos);

        health.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, HEALTH));
        int[] healthIndex = {0};
        health.setText(HEALTH[0], false);
        health.setOnItemClickListener((p, v, pos, id) -> healthIndex[0] = pos);

        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), dateL, date, day);

        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Add observation")
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            GrowthObservation o = new GrowthObservation();
            o.batchId = batchId;
            o.epochDay = day[0];
            o.stage = stages[stageIndex[0]].name();
            o.heightCm = optDouble(height);
            o.stemDiameterMm = optDouble(stem);
            o.leafCount = optInt(leaves);
            o.flowerCount = optInt(flowers);
            o.fruitCount = optInt(fruits);
            o.healthScore = healthIndex[0] == 0 ? -1 : healthIndex[0];
            o.notes = notes.getText() == null ? null : notes.getText().toString();
            String err = ObservationRules.check(o, detail.batch.plantingEpochDay, Formats.todayEpochDay());
            showObsError(form, err);
            if (err != null) return;
            repo.addObservation(o, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long id) {
                    d.dismiss();
                    toast("Observation saved.");
                    load();
                }
                @Override public void onError(Exception e) { showObsError(form, e.getMessage()); }
            });
        });
    }
}
