package com.vgi.feature.research;

import android.os.Bundle;
import android.text.InputType;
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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Experiment;
import com.vgi.domain.usecases.ResearchRules;

import java.util.ArrayList;
import java.util.List;

/** Research trials: the list of experiments and starting a new one. */
public class ResearchFragment extends Fragment {

    private NestedScrollView root;
    private LinearLayout col;
    private VgiRepository repo;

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
        repo.listExperiments(new VgiRepository.Callback<List<Experiment>>() {
            @Override public void onResult(List<Experiment> list) { if (root != null) bind(list); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void bind(List<Experiment> list) {
        col.removeAllViews();
        LinearLayout intro = RViews.card(col);
        RViews.title(intro, "Research Trials", R.drawable.ic_flask);
        RViews.caption(intro, "Compare cultivars, feeds, media or spacing on your own plots. Each plot is a planting "
                + "batch, so harvests and observations you already record become the trial's data. Results show means "
                + "and spread per treatment; no statistical test is made.");
        com.vgi.core.ui.EditGuard.mark(RViews.button(intro, "Start an experiment", true, v -> showNew()));

        LinearLayout card = RViews.card(col);
        RViews.title(card, "Experiments", R.drawable.ic_chart);
        if (list.isEmpty()) RViews.caption(card, "No experiment yet.");
        for (Experiment e : list) {
            View row = Ui.row(card, R.drawable.ic_flask, e.closed ? R.drawable.bg_tile_blue : R.drawable.bg_tile_purple,
                    e.title, e.factor.label + " · " + e.treatments.size() + " treatments · " + e.plotCount + " plots · from "
                            + Formats.date(e.startDay), e.closed ? "Closed" : "Open");
            row.setOnClickListener(v -> ((MainActivity) requireActivity()).push(ExperimentFragment.of(e.id), "Experiment"));
        }
    }

    private void showNew() {
        LinearLayout form = RViews.form(requireContext());
        EditText title = RViews.field(form, "Title", InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        Experiment.Factor[] factors = Experiment.Factor.values();
        List<String> labels = new ArrayList<>();
        for (Experiment.Factor f : factors) labels.add(f.label);
        int[] factor = {0};
        AutoCompleteTextView pick = RViews.dropdown(form, "What is compared", labels);
        pick.setText(labels.get(0), false);
        pick.setOnItemClickListener((p, v, pos, id) -> factor[0] = pos);
        EditText hypothesis = RViews.field(form, "Hypothesis (optional)",
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        TextView error = RViews.error(form);

        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("New experiment")
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Experiment e = new Experiment();
            e.title = RViews.text(title);
            e.hypothesis = RViews.text(hypothesis);
            e.factor = factors[factor[0]];
            e.startDay = Formats.todayEpochDay();
            String err = ResearchRules.validate(e);
            RViews.showError(error, err);
            if (err != null) return;
            repo.addExperiment(e, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long id) {
                    d.dismiss();
                    ((MainActivity) requireActivity()).push(ExperimentFragment.of(id), "Experiment");
                }
                @Override public void onError(Exception ex) { RViews.showError(error, ex.getMessage()); }
            });
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
