package com.vgi.feature.reports;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.export.ReportFiles;
import com.vgi.core.ui.Ui;
import com.vgi.data.dao.ReportDao;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.report.ReportPeriod;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** FR-032: create farm, growth, harvest and economic reports as PDF, XLSX or CSV, then share or save them. */
public class ReportsFragment extends Fragment {

    private static final String[] TYPE_LABELS = {"Farm & locations", "Growth", "Harvest", "Economic", "Soil & fertilizer", "Pests & diseases", "Irrigation", "Environment", "Hydroponics"};
    private static final String[] TYPE_INFO = {
            "Locations with area and active batches, and every batch with its harvest and sales totals. "
                    + "Choose an environment for a greenhouse, rooftop, hydroponic or other environment report.",
            "Every batch and all growth observations: stage, height, leaves, stem, flowers, fruits and health.",
            "Each harvest with rejected and marketable weight, and totals per crop: post-harvest loss and yield per plant.",
            "Revenue, expenses, net result and margin, with every sale and expense and the cost split by category.",
            "Soil and growing-medium tests, fertilizer applied with the N, P2O5 and K2O it supplied, nutrients per area "
                    + "for each location, planned applications and the fertilizer inventory.",
            "Scouting records with severity and share of plants affected, treatments by method, a summary for each "
                    + "problem and the saved symptom checks.",
            "Water applied per location and per method, with the share reaching the roots, every watering record "
                    + "and the active schedules.",
            "Environmental readings entered by hand (temperature, humidity, light, CO₂, pH, EC and more): lowest, "
                    + "average and highest per location and measure, and every reading.",
            "Hydroponic and aeroponic systems with their reservoir, sites, misting cycle and the last full solution "
                    + "change, and every reservoir event in the period: changes, top-ups, pH and EC after, root checks."};

    private View root;
    private VgiRepository repo;
    private int type;
    private int envIndex; // 0 = all
    private int periodIndex;
    private boolean busy;
    private File pendingCopy;
    private ActivityResultLauncher<String> saveCopy;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // "Save a copy": the user picks where (Downloads, SD card, a USB drive...). No storage permission.
        saveCopy = registerForActivityResult(new ActivityResultContracts.CreateDocument(), this::copyTo);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_reports, container, false);
        repo = ServiceLocator.repository(requireContext());

        ChipGroup types = root.findViewById(R.id.r_types);
        for (int i = 0; i < TYPE_LABELS.length; i++) {
            Chip c = Ui.chip(requireContext(), TYPE_LABELS[i]);
            int index = i;
            c.setOnCheckedChangeListener((b, checked) -> {
                if (checked) { type = index; updateOptions(); }
            });
            types.addView(c);
            if (i == 0) c.setChecked(true);
        }

        List<String> envs = new ArrayList<>();
        envs.add("All environments");
        for (EnvironmentType e : EnvironmentType.values()) envs.add(e.getDisplayName());
        AutoCompleteTextView env = root.findViewById(R.id.r_env);
        env.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, envs));
        env.setText(envs.get(0), false);
        env.setOnItemClickListener((p, v, pos, id) -> envIndex = pos);

        List<String> periods = new ArrayList<>();
        for (ReportPeriod p : ReportPeriod.values()) periods.add(p.label());
        AutoCompleteTextView period = root.findViewById(R.id.r_period);
        period.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, periods));
        period.setText(periods.get(0), false);
        period.setOnItemClickListener((p, v, pos, id) -> periodIndex = pos);

        root.findViewById(R.id.r_pdf).setOnClickListener(v -> generate(ReportFiles.Format.PDF));
        root.findViewById(R.id.r_xlsx).setOnClickListener(v -> generate(ReportFiles.Format.XLSX));
        root.findViewById(R.id.r_csv).setOnClickListener(v -> generate(ReportFiles.Format.CSV));

        ((TextView) root.findViewById(R.id.r_note)).setText("Reports are built from your saved records on this device. "
                + "Research reports are made from each experiment in Tools → Research Trials. "
                + "Tap a saved report to open, share or save a copy. Sharing uses an app you choose; VGI itself never uploads anything.");
        updateOptions();
        loadFiles();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void updateOptions() {
        if (root == null) return;
        ((TextView) root.findViewById(R.id.r_type_info)).setText(TYPE_INFO[type]);
        ReportDao.Type t = ReportDao.Type.values()[type];
        root.findViewById(R.id.r_env_layout).setVisibility(t == ReportDao.Type.ECONOMIC ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.r_period_layout).setVisibility(
                t != ReportDao.Type.FARM && t != ReportDao.Type.GROWTH ? View.VISIBLE : View.GONE);
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    private void generate(ReportFiles.Format format) {
        if (busy) return;
        busy = true;
        ReportDao.Type t = ReportDao.Type.values()[type];
        EnvironmentType env = envIndex == 0 ? null : EnvironmentType.values()[envIndex - 1];
        toast("Creating " + format.name() + "…");
        repo.generateReport(t, env, ReportPeriod.values()[periodIndex], format, new VgiRepository.Callback<File>() {
            @Override public void onResult(File f) {
                busy = false;
                if (root == null) return;
                loadFiles();
                fileActions(f, "Report saved");
            }
            @Override public void onError(Exception e) {
                busy = false;
                toast("Could not create the report: " + e.getMessage());
            }
        });
    }

    private void loadFiles() {
        repo.listReports(new VgiRepository.Callback<List<File>>() {
            @Override public void onResult(List<File> files) {
                if (root != null) bindFiles(files);
            }
        });
    }

    private void bindFiles(List<File> files) {
        LinearLayout list = root.findViewById(R.id.r_files);
        list.removeAllViews();
        if (files.isEmpty()) {
            TextView t = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
            t.setText("No reports yet.");
            list.addView(t);
            return;
        }
        DateFormat df = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (File f : files) {
            ReportFiles.Format fmt = ReportFiles.Format.of(f);
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_ledger_row, list, false);
            ImageView icon = row.findViewById(R.id.row_icon);
            icon.setImageResource(fmt == ReportFiles.Format.CSV ? R.drawable.ic_database
                    : fmt == ReportFiles.Format.XLSX ? R.drawable.ic_grid : R.drawable.ic_box);
            icon.setBackgroundResource(fmt == ReportFiles.Format.CSV ? R.drawable.bg_tile_blue
                    : fmt == ReportFiles.Format.XLSX ? R.drawable.bg_tile_green : R.drawable.bg_tile_red);
            ((TextView) row.findViewById(R.id.row_title)).setText(niceName(f));
            ((TextView) row.findViewById(R.id.row_subtitle)).setText(df.format(new Date(f.lastModified())) + " · " + size(f.length()));
            ((TextView) row.findViewById(R.id.row_value)).setText(fmt == null ? "" : fmt.name());
            row.setOnClickListener(v -> fileActions(f, null));
            row.setOnLongClickListener(v -> { confirmDelete(f); return true; });
            list.addView(row);
        }
    }

    /** "vgi_harvest_greenhouse_2026-12-20_101500.pdf" -> "Harvest · greenhouse". */
    private static String niceName(File f) {
        String n = f.getName().replaceFirst("^vgi_", "").replaceFirst("_\\d{4}-\\d{2}-\\d{2}_\\d{6}\\.\\w+$", "");
        String[] parts = n.split("_", 2);
        String head = parts[0].isEmpty() ? n : Character.toUpperCase(parts[0].charAt(0)) + parts[0].substring(1);
        return parts.length > 1 ? head + " · " + parts[1].replace('_', ' ') : head;
    }

    private static String size(long bytes) {
        return bytes < 1024 ? bytes + " B" : bytes < 1024 * 1024
                ? String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
                : String.format(Locale.getDefault(), "%.1f MB", bytes / 1048576.0);
    }

    private Uri uri(File f) {
        return FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".reports", f);
    }

    private void fileActions(File f, @Nullable String title) {
        String[] actions = {"Open", "Share…", "Save a copy…", "Delete"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle((title != null ? title + ": " : "") + niceName(f) + " ("
                        + (ReportFiles.Format.of(f) == null ? "file" : ReportFiles.Format.of(f).name()) + ")")
                .setItems(actions, (d, which) -> {
                    if (which == 0) open(f);
                    else if (which == 1) share(f);
                    else if (which == 2) { pendingCopy = f; saveCopy.launch(f.getName()); }
                    else confirmDelete(f);
                })
                .show();
    }

    private void open(File f) {
        ReportFiles.Format fmt = ReportFiles.Format.of(f);
        Intent i = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri(f), fmt == null ? "*/*" : fmt.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast("No app on this device can open " + (fmt == null ? "this file" : fmt.name() + " files")
                    + ". Use Share or Save a copy instead.");
        }
    }

    private void share(File f) {
        ReportFiles.Format fmt = ReportFiles.Format.of(f);
        Intent send = new Intent(Intent.ACTION_SEND)
                .setType(fmt == null ? "*/*" : fmt.mime)
                .putExtra(Intent.EXTRA_STREAM, uri(f))
                .putExtra(Intent.EXTRA_SUBJECT, niceName(f))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(send, "Share report"));
        } catch (ActivityNotFoundException e) {
            toast("No app is available to share with.");
        }
    }

    private void copyTo(@Nullable Uri target) {
        File src = pendingCopy;
        pendingCopy = null;
        if (target == null || src == null) return;
        repo.run(() -> {
            try (InputStream in = new FileInputStream(src);
                 OutputStream out = requireContext().getContentResolver().openOutputStream(target)) {
                if (out == null) throw new java.io.IOException("The chosen location cannot be written.");
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            return true;
        }, new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean ok) { toast("Copy saved."); }
            @Override public void onError(Exception e) { toast("Could not save the copy: " + e.getMessage()); }
        });
    }

    private void confirmDelete(File f) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete " + f.getName() + "?")
                .setPositiveButton(R.string.delete, (d, w) -> {
                    if (!f.delete()) toast("Could not delete the file.");
                    loadFiles();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }
}
