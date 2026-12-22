package com.vgi.feature.pests;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Diagnosis;
import com.vgi.domain.models.PestOverview;
import com.vgi.domain.models.Symptom;
import com.vgi.domain.usecases.ProblemLibrary;
import com.vgi.domain.usecases.SymptomMatcher;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** FR-022: tick the signs seen, get the library entries that fit them best, keep the result. */
public class SymptomCheckFragment extends Fragment {

    private static final int SHOWN = 5;

    private View root;
    private VgiRepository repo;
    private ProblemLibrary lib;
    private List<PestOverview.Crop> crops = new ArrayList<>();
    /** -1 = any crop. */
    private int crop = -1;
    private final Set<String> ticked = new LinkedHashSet<>();
    private final List<MaterialCheckBox> boxes = new ArrayList<>();
    private List<SymptomMatcher.Match> matches = new ArrayList<>();
    private boolean saved;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_symptom_check, container, false);
        repo = ServiceLocator.repository(requireContext());
        root.findViewById(R.id.sc_clear).setOnClickListener(v -> {
            for (MaterialCheckBox c : boxes) c.setChecked(false);
        });
        root.findViewById(R.id.sc_save).setOnClickListener(v -> save());
        repo.loadLibrary(new VgiRepository.Callback<ProblemLibrary>() {
            @Override public void onResult(ProblemLibrary value) {
                if (root == null) return;
                lib = value;
                buildChips();
                repo.listCheckerCrops(new VgiRepository.Callback<List<PestOverview.Crop>>() {
                    @Override public void onResult(List<PestOverview.Crop> list) {
                        if (root == null) return;
                        crops = list;
                        bindCrops();
                    }
                });
                update();
            }
            @Override public void onError(Exception e) { toast("The pest library could not be read: " + e.getMessage()); }
        });
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
        boxes.clear();
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    private void bindCrops() {
        List<String> labels = new ArrayList<>();
        labels.add("Any crop");
        for (PestOverview.Crop c : crops) labels.add(c.batchId > 0 ? c.name + " (growing)" : c.name);
        AutoCompleteTextView view = root.findViewById(R.id.sc_crop);
        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        view.setText(labels.get(crop + 1), false);
        view.setOnItemClickListener((p, v, pos, id) -> {
            crop = pos - 1;
            saved = false;
            update();
        });
    }

    private void buildChips() {
        LinearLayout groups = root.findViewById(R.id.sc_groups);
        groups.removeAllViews();
        boxes.clear();
        for (Symptom.Group g : Symptom.Group.values()) {
            TextView h = new TextView(requireContext(), null, 0, R.style.VGI_Body);
            h.setText(g.label());
            h.setTypeface(h.getTypeface(), Typeface.BOLD);
            h.setPadding(0, groups.getChildCount() == 0 ? 0 : Ui.dp(requireContext(), 10), 0, Ui.dp(requireContext(), 2));
            groups.addView(h);
            for (Symptom s : lib.symptoms.values()) {
                if (s.group != g) continue;
                MaterialCheckBox c = new MaterialCheckBox(requireContext());
                c.setText(s.label);
                c.setTextAppearance(R.style.VGI_Body);
                c.setPadding(Ui.dp(requireContext(), 6), Ui.dp(requireContext(), 6), 0, Ui.dp(requireContext(), 6));
                c.setChecked(ticked.contains(s.code));
                c.setOnCheckedChangeListener((b, checked) -> {
                    if (checked) ticked.add(s.code); else ticked.remove(s.code);
                    saved = false;
                    update();
                });
                boxes.add(c);
                groups.addView(c);
            }
        }
    }

    private String family() {
        return crop >= 0 && crop < crops.size() ? crops.get(crop).family : null;
    }

    private void update() {
        if (root == null || lib == null) return;
        LinearLayout list = root.findViewById(R.id.sc_results);
        list.removeAllViews();
        matches = SymptomMatcher.rank(lib.problems, ticked, family(), SHOWN);
        View save = root.findViewById(R.id.sc_save);
        save.setEnabled(!ticked.isEmpty() && !saved);
        root.findViewById(R.id.sc_clear).setVisibility(ticked.isEmpty() ? View.GONE : View.VISIBLE);
        if (ticked.isEmpty()) {
            list.addView(ProblemViews.caption(requireContext(), "Tick the signs you see above."));
            return;
        }
        if (matches.isEmpty()) {
            list.addView(ProblemViews.caption(requireContext(), "No library entry fits these signs well. "
                    + "Check the roots and the undersides of leaves, tick anything else you see, or ask a local extension service."));
            return;
        }
        for (SymptomMatcher.Match m : matches) {
            StringBuilder sub = new StringBuilder(m.problem.type.label()).append(" · fits ");
            sub.append(m.matched.size()).append(" of ").append(ticked.size()).append(ticked.size() == 1 ? " sign" : " signs");
            if (m.unusualHost) sub.append(" · not usual on this crop");
            View row = ProblemViews.row(list, ProblemViews.icon(m.problem.type), ProblemViews.bg(m.problem.type),
                    m.problem.name, sub.toString(), m.confidence());
            row.setOnClickListener(v -> ProblemViews.showDetail(requireContext(), lib, m.problem, null, null));
        }
        list.addView(ProblemViews.caption(requireContext(), "Strong, possible and weak say how well each description fits "
                + "the signs you ticked; they are not probabilities. Tap an entry to compare all its signs."));
    }

    private void save() {
        if (ticked.isEmpty()) return;
        Diagnosis d = new Diagnosis();
        d.day = Formats.todayEpochDay();
        d.cropName = crop >= 0 && crop < crops.size() ? crops.get(crop).name : null;
        StringBuilder codes = new StringBuilder();
        for (String s : ticked) codes.append(codes.length() > 0 ? "," : "").append(s);
        d.symptoms = codes.toString();
        if (!matches.isEmpty()) {
            d.topCode = matches.get(0).problem.code;
            d.topName = matches.get(0).problem.name;
            d.score = matches.get(0).score;
        }
        repo.saveDiagnosis(d, new VgiRepository.Callback<Long>() {
            @Override public void onResult(Long value) {
                saved = true;
                update();
                toast("Saved to the symptom-check history.");
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }
}
