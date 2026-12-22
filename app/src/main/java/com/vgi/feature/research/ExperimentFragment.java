package com.vgi.feature.research;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AutoCompleteTextView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;
import androidx.core.widget.NestedScrollView;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.export.ReportFiles;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Experiment;
import com.vgi.domain.models.FarmLedger;
import com.vgi.domain.models.PlantingBatch;
import com.vgi.domain.usecases.ResearchRules;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** One research experiment: its treatments and plots, the comparison, the conclusion and the report. */
public class ExperimentFragment extends Fragment {

    private static final String ARG = "experiment";

    public static ExperimentFragment of(long id) {
        ExperimentFragment f = new ExperimentFragment();
        Bundle b = new Bundle();
        b.putLong(ARG, id);
        f.setArguments(b);
        return f;
    }

    private NestedScrollView root;
    private LinearLayout col;
    private VgiRepository repo;
    private Experiment data;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = new NestedScrollView(requireContext());
        col = new LinearLayout(requireContext());
        col.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(requireContext(), 12);
        col.setPadding(p, p, p, p);
        root.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        repo = ServiceLocator.repository(requireContext());
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadExperiment(requireArguments().getLong(ARG), new VgiRepository.Callback<Experiment>() {
            @Override public void onResult(Experiment e) {
                if (root == null) return;
                data = e;
                col.removeAllViews();
                if (e == null) RViews.caption(col, "This experiment no longer exists.");
                else bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    // ---------------------------------------------------------------- screen

    private void bind() {
        Experiment e = data;
        LinearLayout head = RViews.card(col);
        RViews.title(head, e.title, R.drawable.ic_flask);
        RViews.caption(head, "Compares " + e.factor.label.toLowerCase() + " · started " + Formats.date(e.startDay)
                + (e.closed ? " · closed" : " · open"));
        if (e.hypothesis != null) RViews.caption(head, "Hypothesis: " + e.hypothesis);
        if (e.conclusion != null) RViews.caption(head, "Conclusion: " + e.conclusion);

        List<String> cautions = ResearchRules.cautions(e);
        if (!cautions.isEmpty()) {
            LinearLayout c = RViews.card(col);
            RViews.title(c, "Read With Care", R.drawable.ic_warning);
            for (String s : cautions) RViews.caption(c, s);
        }

        LinearLayout cmp = RViews.card(col);
        RViews.title(cmp, "Comparison", R.drawable.ic_chart);
        Experiment.Treatment control = ResearchRules.control(e);
        double controlKg = control == null ? Double.NaN : ResearchRules.summarize(control.plots, Experiment.Plot::kgPerPlant).mean;
        if (e.treatments.isEmpty()) RViews.caption(cmp, "Add treatments and plots to see a comparison.");
        for (Experiment.Treatment t : e.treatments) {
            ResearchRules.Summary kg = ResearchRules.summarize(t.plots, Experiment.Plot::kgPerPlant);
            ResearchRules.Summary days = ResearchRules.summarize(t.plots, Experiment.Plot::daysToFirstHarvest);
            ResearchRules.Summary height = ResearchRules.summarize(t.plots, p -> p.heightCm);
            StringBuilder sub = new StringBuilder(t.plots.size() + (t.plots.size() == 1 ? " plot" : " plots"));
            sub.append(" · harvest ").append(Double.isNaN(kg.mean) ? "none yet" : Formats.number(kg.mean, 3) + " kg/plant"
                    + (Double.isNaN(kg.sd) ? "" : " ± " + Formats.number(kg.sd, 3)) + " (n " + kg.n + ")");
            if (!Double.isNaN(days.mean)) sub.append(" · first harvest after ").append(Math.round(days.mean)).append(" days");
            if (!Double.isNaN(height.mean)) sub.append(" · height ").append(Formats.compact(height.mean, 1)).append(" cm");
            double diff = t.control ? Double.NaN : ResearchRules.differencePct(kg.mean, controlKg);
            String value = t.control ? "Control" : Double.isNaN(diff) ? "" : (diff >= 0 ? "+" : "") + Math.round(diff) + " %";
            View row = Ui.row(cmp, R.drawable.ic_trend, t.control ? R.drawable.bg_tile_blue : R.drawable.bg_tile_green,
                    t.name, sub.toString(), value);
            ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(4);
        }
        if (control != null && !e.treatments.isEmpty()) {
            RViews.caption(cmp, "The % is the difference in harvest per plant from the control. ± is the spread between plots.");
        }

        LinearLayout plots = RViews.card(col);
        RViews.title(plots, "Treatments and Plots", R.drawable.ic_grid);
        for (Experiment.Treatment t : e.treatments) {
            View head2 = Ui.row(plots, R.drawable.ic_flask, t.control ? R.drawable.bg_tile_blue : R.drawable.bg_tile_purple,
                    t.name + (t.control ? " (control)" : ""), t.description == null ? "Treatment" : t.description, "");
            head2.setOnLongClickListener(v -> { confirm("Remove the treatment " + t.name + " and its plot links? "
                    + "The batches and their records stay.", () -> repo.deleteTreatment(t.id, done("Treatment removed.", null, null))); return true; });
            if (t.plots.isEmpty()) RViews.caption(plots, "No plots in " + t.name + " yet.");
            for (Experiment.Plot p : t.plots) {
                View row = Ui.row(plots, R.drawable.ic_leaf, R.drawable.bg_tile_teal, p.crop + " · " + p.location,
                        "Planted " + Formats.date(p.plantingDay) + " · " + p.plants + " plants · " + p.harvests + " harvests, "
                                + Formats.number(p.harvestKg, 2) + " kg", "");
                row.setOnClickListener(v -> ((MainActivity) requireActivity()).push(
                        com.vgi.feature.batch.BatchFragment.of(p.batchId), getString(R.string.title_batch)));
                row.setOnLongClickListener(v -> { confirm("Remove this plot from " + t.name + "? The batch and its records stay.",
                        () -> repo.deletePlot(p.id, done("Plot removed.", null, null))); return true; });
            }
        }
        if (!e.closed) {
            com.vgi.core.ui.EditGuard.mark(RViews.button(plots, "Add a treatment", false, v -> addTreatment()));
            com.vgi.core.ui.EditGuard.mark(RViews.button(plots, "Add a plot (a planting batch)", false, v -> addPlot()));
        }
        RViews.caption(plots, "Tap a plot to open its batch and record harvests or observations there. Long-press a "
                + "treatment or plot to remove it.");

        LinearLayout act = RViews.card(col);
        RViews.title(act, "Report and Status", R.drawable.ic_dashboard);
        RViews.button(act, "Export research report", true, v -> export());
        com.vgi.core.ui.EditGuard.mark(RViews.button(act, e.closed ? "Reopen the experiment" : "Close with a conclusion", false, v -> close()));
        com.vgi.core.ui.EditGuard.mark(RViews.button(act, "Delete the experiment", false, v -> confirm("Delete \"" + e.title + "\"? Its batches and their "
                + "records stay.", () -> repo.deleteExperiment(e.id, new VgiRepository.Callback<Boolean>() {
                    @Override public void onResult(Boolean value) { if (isAdded()) getParentFragmentManager().popBackStack(); }
                    @Override public void onError(Exception ex) { toast(ex.getMessage()); }
                }))));
    }

    // ---------------------------------------------------------------- dialogs

    private void addTreatment() {
        LinearLayout form = RViews.form(requireContext());
        TextView error = RViews.error(form);
        EditText name = RViews.field(form, "Name, e.g. Variety A", InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText desc = RViews.field(form, "What differs (optional)", InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        CheckBox control = new CheckBox(requireContext());
        control.setText("This is the control (the usual practice)");
        control.setChecked(ResearchRules.control(data) == null);
        form.addView(control);
        AlertDialog d = dialog("Add a treatment", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String n = RViews.text(name);
            String err = ResearchRules.validateTreatment(n, data.treatments, control.isChecked());
            RViews.showError(error, err);
            if (err != null) return;
            repo.addTreatment(data.id, n, RViews.text(desc), control.isChecked(), done("Treatment added.", d, error));
        });
    }

    private void addPlot() {
        if (data.treatments.isEmpty()) {
            toast("Add a treatment first.");
            return;
        }
        repo.loadLedger(new VgiRepository.Callback<FarmLedger>() {
            @Override public void onResult(FarmLedger ledger) { if (root != null) addPlot(ledger.batches); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void addPlot(List<PlantingBatch> all) {
        List<PlantingBatch> free = new ArrayList<>();
        for (PlantingBatch b : all) if (ResearchRules.validatePlot(data, b.id) == null) free.add(b);
        if (free.isEmpty()) {
            toast("Every batch is already a plot here. Plant a batch at a location first (Farm → a location → Plant a batch).");
            return;
        }
        LinearLayout form = RViews.form(requireContext());
        TextView error = RViews.error(form);
        List<String> tNames = new ArrayList<>();
        for (Experiment.Treatment t : data.treatments) tNames.add(t.name + (t.control ? " (control)" : ""));
        int[] treatment = {0};
        AutoCompleteTextView tPick = RViews.dropdown(form, "Treatment", tNames);
        tPick.setText(tNames.get(0), false);
        tPick.setOnItemClickListener((p, v, pos, id) -> treatment[0] = pos);
        List<String> bNames = new ArrayList<>();
        for (PlantingBatch b : free) bNames.add(b.speciesName + " · " + b.locationName + " · " + b.plantCount
                + " plants · " + Formats.date(b.plantingEpochDay));
        int[] batch = {-1};
        AutoCompleteTextView bPick = RViews.dropdown(form, "Batch", bNames);
        bPick.setOnItemClickListener((p, v, pos, id) -> batch[0] = pos);
        RViews.caption(form, "Use batches of the same size and sowing date where you can, so the treatment is the only difference.");
        AlertDialog d = dialog("Add a plot", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (batch[0] < 0) {
                RViews.showError(error, "Choose a batch.");
                return;
            }
            repo.addPlot(data.id, data.treatments.get(treatment[0]).id, free.get(batch[0]).id, done("Plot added.", d, error));
        });
    }

    private void close() {
        if (data.closed) {
            repo.closeExperiment(data.id, false, data.conclusion, done("Experiment reopened.", null, null));
            return;
        }
        LinearLayout form = RViews.form(requireContext());
        TextView error = RViews.error(form);
        EditText text = RViews.field(form, "Conclusion", InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        if (data.conclusion != null) text.setText(data.conclusion);
        AlertDialog d = dialog("Close the experiment", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                repo.closeExperiment(data.id, true, RViews.text(text), done("Experiment closed.", d, error)));
    }

    private void export() {
        String[] formats = {"PDF", "CSV", "Excel (XLSX)"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Export research report")
                .setItems(formats, (dd, which) -> repo.exportExperiment(data.id, ReportFiles.Format.values()[which],
                        new VgiRepository.Callback<File>() {
                            @Override public void onResult(File f) { exported(f); }
                            @Override public void onError(Exception e) { toast("The report was not made: " + e.getMessage()); }
                        }))
                .show();
    }

    private void exported(File f) {
        if (!isAdded()) return;
        ReportFiles.Format fmt = ReportFiles.Format.of(f);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Report saved")
                .setMessage(f.getName() + "\n\nIt is also listed in Reports.")
                .setPositiveButton("Share", (dd, w) -> {
                    Intent send = new Intent(Intent.ACTION_SEND)
                            .setType(fmt == null ? "*/*" : fmt.mime)
                            .putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(requireContext(),
                                    requireContext().getPackageName() + ".reports", f))
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        startActivity(Intent.createChooser(send, "Share report"));
                    } catch (ActivityNotFoundException e) {
                        toast("No app is available to share with.");
                    }
                })
                .setNegativeButton(R.string.ok, null)
                .show();
    }

    // ---------------------------------------------------------------- helpers

    private AlertDialog dialog(String title, View form) {
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        return d;
    }

    private void confirm(String message, Runnable action) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(message)
                .setPositiveButton(R.string.delete, (d, w) -> action.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private <T> VgiRepository.Callback<T> done(String message, @Nullable AlertDialog d, @Nullable TextView error) {
        return new VgiRepository.Callback<T>() {
            @Override public void onResult(T value) {
                if (d != null) d.dismiss();
                toast(message);
                load();
            }
            @Override public void onError(Exception e) {
                if (error != null) RViews.showError(error, e.getMessage());
                else toast(e.getMessage());
            }
        };
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
