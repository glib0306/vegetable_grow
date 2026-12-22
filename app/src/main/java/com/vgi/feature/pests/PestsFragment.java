package com.vgi.feature.pests;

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
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Diagnosis;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.PestOverview;
import com.vgi.domain.models.PestRecord;
import com.vgi.domain.models.PlantProblem;
import com.vgi.domain.usecases.PestRules;
import com.vgi.domain.usecases.ProblemLibrary;
import com.vgi.domain.usecases.SymptomMatcher;

import java.util.ArrayList;
import java.util.List;

/** FR-022 symptom checking and history, FR-023 pest and disease scouting, treatments and library. */
public class PestsFragment extends Fragment {

    private static final String ARG_LOCATION = "location";
    private static final String[] SEVERITY_SHORT = {"", "Trace", "Light", "Moderate", "Heavy", "Severe"};

    private View root;
    private VgiRepository repo;
    private PestOverview data;
    private ProblemLibrary lib;
    private Long locationId;

    public static PestsFragment of(long locationId) {
        PestsFragment f = new PestsFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_LOCATION, locationId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_pests, container, false);
        repo = ServiceLocator.repository(requireContext());
        if (getArguments() != null && getArguments().containsKey(ARG_LOCATION)) locationId = getArguments().getLong(ARG_LOCATION);

        root.findViewById(R.id.pf_check).setOnClickListener(v ->
                main().push(new SymptomCheckFragment(), getString(R.string.title_symptoms)));
        root.findViewById(R.id.pf_scout).setOnClickListener(v -> showRecord(PestRecord.Kind.OBSERVATION, null, null));
        root.findViewById(R.id.pf_treat).setOnClickListener(v -> showRecord(PestRecord.Kind.TREATMENT, null, null));
        root.findViewById(R.id.pf_library).setOnClickListener(v ->
                main().push(new PestLibraryFragment(), getString(R.string.title_pest_library)));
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

    private MainActivity main() { return (MainActivity) requireActivity(); }

    private void load() {
        repo.loadLibrary(new VgiRepository.Callback<ProblemLibrary>() {
            @Override public void onResult(ProblemLibrary value) {
                lib = value;
                repo.loadPests(locationId, new VgiRepository.Callback<PestOverview>() {
                    @Override public void onResult(PestOverview o) {
                        if (root == null) return;
                        data = o;
                        if (o.location != null) locationId = o.location.id;
                        bind();
                    }
                    @Override public void onError(Exception e) { toast(e.getMessage()); }
                });
            }
            @Override public void onError(Exception e) { toast("The pest library could not be read: " + e.getMessage()); }
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    private VgiRepository.Callback<Boolean> done(String message) {
        return new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean value) { toast(message); load(); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        };
    }

    // ---------------------------------------------------------------- binding

    private void bind() {
        bindLocation();
        bindCurrent();
        bindRecords();
        bindDiagnoses();
        int[] n = new int[PlantProblem.Type.values().length];
        for (PlantProblem p : lib.problems) n[p.type.ordinal()]++;
        ((TextView) root.findViewById(R.id.pf_library_info)).setText(lib.problems.size() + " entries: "
                + n[0] + " pests, " + n[1] + " diseases, " + n[2] + " nutrient deficiencies and " + n[3]
                + " disorders, with signs, prevention and control. Tap to browse or search.");
    }

    private void bindLocation() {
        AutoCompleteTextView loc = root.findViewById(R.id.pf_location);
        TextView crops = root.findViewById(R.id.pf_crops);
        List<String> labels = new ArrayList<>();
        for (Location l : data.locations) labels.add(l.name + " · " + l.environment.getDisplayName());
        loc.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        loc.setOnItemClickListener((p, v, pos, id) -> {
            locationId = data.locations.get(pos).id;
            load();
        });
        boolean has = data.location != null;
        root.findViewById(R.id.pf_scout).setAlpha(has ? 1f : 0.4f);
        root.findViewById(R.id.pf_treat).setAlpha(has ? 1f : 0.4f);
        if (!has) {
            loc.setText("", false);
            crops.setText("Add a location in Farm to keep scouting and treatment records. The symptom checker and library work without one.");
            return;
        }
        loc.setText(labels.get(data.locations.indexOf(data.location)), false);
        StringBuilder b = new StringBuilder();
        if (data.crops.isEmpty()) b.append("No crop growing here");
        else {
            b.append("Growing: ");
            for (int i = 0; i < data.crops.size(); i++) b.append(i > 0 ? ", " : "").append(data.crops.get(i).name);
        }
        crops.setText(b);
    }

    private PlantProblem problem(String code) {
        return code == null ? null : lib.find(code);
    }

    private void bindCurrent() {
        LinearLayout list = root.findViewById(R.id.pf_current);
        list.removeAllViews();
        if (data.location == null) {
            list.addView(ProblemViews.caption(requireContext(), "No location yet."));
            return;
        }
        List<PestRules.Current> current = PestRules.current(data.records, Formats.todayEpochDay());
        if (current.isEmpty()) {
            list.addView(ProblemViews.caption(requireContext(), "Nothing seen here in the last " + PestRules.CURRENT_DAYS
                    + " days. Scout regularly: look under leaves and at growing tips, and record what you find."));
            return;
        }
        for (PestRules.Current c : current) {
            PlantProblem p = problem(c.code);
            List<String> parts = new ArrayList<>();
            parts.add("Seen " + Formats.date(c.lastSeen.day));
            if (c.trend > 0) parts.add("getting worse");
            else if (c.trend < 0) parts.add("easing");
            if (c.treatedSince()) parts.add("treated " + Formats.date(c.lastTreatment.day) + ", check again");
            else if (c.lastTreatment == null) parts.add("not treated");
            String value = c.lastSeen.severity > 0 ? SEVERITY_SHORT[c.lastSeen.severity] : "";
            View row = ProblemViews.row(list, p != null ? ProblemViews.icon(p.type) : R.drawable.ic_bug,
                    c.lastSeen.severity >= 4 ? R.drawable.bg_tile_red : c.trend > 0 ? R.drawable.bg_tile_red : R.drawable.bg_tile_gold,
                    c.name, join(parts), value);
            row.setOnClickListener(v -> {
                if (p != null) ProblemViews.showDetail(requireContext(), lib, p, "Record treatment",
                        () -> showRecord(PestRecord.Kind.TREATMENT, c.name, c.code));
                else showRecordDetail(c.lastSeen);
            });
        }
    }

    private static String join(List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) if (p != null && !p.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }

    private void bindRecords() {
        LinearLayout list = root.findViewById(R.id.pf_records);
        list.removeAllViews();
        if (data.location == null) return;
        if (data.records.isEmpty()) {
            list.addView(ProblemViews.caption(requireContext(), "No scouting or treatments recorded here yet."));
            return;
        }
        for (PestRecord r : data.records) {
            View row;
            String crop = r.cropName != null ? r.cropName : null;
            if (r.kind == PestRecord.Kind.TREATMENT) {
                List<String> parts = new ArrayList<>();
                parts.add(Formats.date(r.day));
                parts.add(crop);
                parts.add(r.method != null ? r.method.label() : null);
                parts.add(r.treatment);
                row = ProblemViews.row(list, R.drawable.ic_flask, r.method == PestRecord.Method.CHEMICAL
                        ? R.drawable.bg_tile_purple : R.drawable.bg_tile_green, "Treated · " + r.problemName, join(parts), "");
            } else {
                PlantProblem p = problem(r.problemCode);
                List<String> parts = new ArrayList<>();
                parts.add(Formats.date(r.day));
                parts.add(crop);
                if (!Double.isNaN(r.incidencePct)) parts.add(Formats.compact(r.incidencePct, 1) + " % of plants");
                if (!Double.isNaN(r.count)) parts.add(Formats.compact(r.count, 1) + " counted");
                row = ProblemViews.row(list, p != null ? ProblemViews.icon(p.type) : R.drawable.ic_bug,
                        p != null ? ProblemViews.bg(p.type) : R.drawable.bg_tile_red, r.problemName, join(parts),
                        r.severity > 0 ? SEVERITY_SHORT[r.severity] : "");
            }
            row.setOnClickListener(v -> showRecordDetail(r));
            row.setOnLongClickListener(v -> { confirmDelete(r); return true; });
        }
    }

    private void bindDiagnoses() {
        LinearLayout list = root.findViewById(R.id.pf_diagnoses);
        list.removeAllViews();
        if (data.diagnoses.isEmpty()) {
            list.addView(ProblemViews.caption(requireContext(),
                    "No saved checks. Use Check Symptoms to compare what you see with the library."));
            return;
        }
        for (Diagnosis d : data.diagnoses) {
            int n = d.symptoms.split(",").length;
            String sub = join(java.util.Arrays.asList(Formats.date(d.day), d.cropName, n + (n == 1 ? " sign" : " signs")));
            View row = ProblemViews.row(list, R.drawable.ic_search, R.drawable.bg_tile_purple,
                    d.topName != null ? d.topName : "No match in the library", sub,
                    d.topName != null ? SymptomMatcher.confidence(d.score) : "");
            row.setOnClickListener(v -> showDiagnosis(d));
            row.setOnLongClickListener(v -> { confirmDelete(d); return true; });
        }
    }

    // ---------------------------------------------------------------- details

    private void showRecordDetail(PestRecord r) {
        List<String> lines = new ArrayList<>();
        lines.add(Formats.date(r.day) + " · " + r.locationName + (r.cropName != null ? " · " + r.cropName : ""));
        if (r.kind == PestRecord.Kind.TREATMENT) {
            if (r.method != null) lines.add("Method: " + r.method.label());
            if (r.treatment != null) lines.add("Done: " + r.treatment);
        } else {
            if (r.severity > 0) lines.add("Severity: " + PestRecord.SEVERITY[r.severity]);
            if (!Double.isNaN(r.incidencePct)) lines.add("Plants affected: " + Formats.compact(r.incidencePct, 1) + " %");
            if (!Double.isNaN(r.count)) lines.add("Pests counted: " + Formats.compact(r.count, 1));
        }
        if (r.notes != null) lines.add(r.notes);
        StringBuilder b = new StringBuilder();
        for (String l : lines) b.append(b.length() > 0 ? "\n" : "").append(l);
        PlantProblem p = problem(r.problemCode);
        MaterialAlertDialogBuilder d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle((r.kind == PestRecord.Kind.TREATMENT ? "Treatment · " : "Scouting · ") + r.problemName)
                .setMessage(b)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.delete, (x, w) -> confirmDelete(r));
        if (r.kind == PestRecord.Kind.OBSERVATION) {
            d.setNegativeButton("Treat…", (x, w) -> showRecord(PestRecord.Kind.TREATMENT, r.problemName, r.problemCode));
        } else if (p != null) {
            d.setNegativeButton("Library", (x, w) -> ProblemViews.showDetail(requireContext(), lib, p, null, null));
        }
        d.show();
    }

    private void confirmDelete(PestRecord r) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete this " + (r.kind == PestRecord.Kind.TREATMENT ? "treatment" : "scouting record")
                        + " of " + Formats.date(r.day) + "? This cannot be undone.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deletePestRecord(r.id, done("Record deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDiagnosis(Diagnosis d) {
        StringBuilder b = new StringBuilder(Formats.date(d.day));
        if (d.cropName != null) b.append(" · ").append(d.cropName);
        b.append("\n\nSigns ticked:");
        for (String code : d.symptoms.split(",")) {
            if (lib.symptoms.containsKey(code)) b.append("\n• ").append(lib.symptoms.get(code).label);
        }
        b.append("\n\n");
        if (d.topName != null) {
            b.append("Best match: ").append(d.topName).append(" (").append(SymptomMatcher.confidence(d.score).toLowerCase())
                    .append(" match)");
        } else {
            b.append("No library entry matched these signs.");
        }
        if (d.notes != null) b.append("\n\n").append(d.notes);
        PlantProblem p = problem(d.topCode);
        MaterialAlertDialogBuilder dlg = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Symptom check")
                .setMessage(b)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.delete, (x, w) -> confirmDelete(d));
        if (p != null) dlg.setNegativeButton("Open entry", (x, w) -> ProblemViews.showDetail(requireContext(), lib, p, null, null));
        dlg.show();
    }

    private void confirmDelete(Diagnosis d) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete the symptom check of " + Formats.date(d.day) + "?")
                .setPositiveButton(R.string.delete, (x, w) -> repo.deleteDiagnosis(d.id, done("Check deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- record dialog

    /**
     * @param name a problem to start with (from a sighting or the library), or null
     * @param code its library code, or null
     */
    void showRecord(PestRecord.Kind kind, @Nullable String name, @Nullable String code) {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        boolean treat = kind == PestRecord.Kind.TREATMENT;
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pest, null);

        List<PlantProblem> all = lib.search("", null);
        List<String> names = new ArrayList<>();
        for (PlantProblem p : all) names.add(p.name);
        AutoCompleteTextView problemView = form.findViewById(R.id.pr_problem);
        problemView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        if (name != null) problemView.setText(name, false);
        TextView info = form.findViewById(R.id.pr_problem_info);
        Runnable refreshInfo = () -> {
            PlantProblem p = byName(problemView.getText().toString());
            if (p == null) info.setText(problemView.getText().toString().trim().isEmpty()
                    ? "Pick from the library or type any name." : "Not in the library; it is saved as typed.");
            else if (treat) info.setText(p.type.label() + ". Without chemicals: " + p.control);
            else info.setText(p.type.label() + " · " + p.cause + ". Monitoring: " + p.monitoring);
        };
        problemView.setOnItemClickListener((pa, v, pos, id) -> refreshInfo.run());
        Ui.onChange(refreshInfo, problemView);
        refreshInfo.run();

        List<String> crops = new ArrayList<>();
        crops.add("Whole location");
        for (PestOverview.Crop c : data.crops) crops.add(c.name);
        AutoCompleteTextView cropView = form.findViewById(R.id.pr_crop);
        cropView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, crops));
        int[] crop = {data.crops.size() == 1 ? 1 : 0};
        cropView.setText(crops.get(crop[0]), false);
        cropView.setOnItemClickListener((p, v, pos, id) -> crop[0] = pos);
        form.findViewById(R.id.pr_crop_layout).setVisibility(data.crops.isEmpty() ? View.GONE : View.VISIBLE);

        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.pr_date_layout), form.findViewById(R.id.pr_date), day);

        PestRecord.Method[] methods = PestRecord.Method.values();
        List<String> methodLabels = new ArrayList<>();
        for (PestRecord.Method m : methods) methodLabels.add(m.label());
        AutoCompleteTextView methodView = form.findViewById(R.id.pr_method);
        methodView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, methodLabels));
        int[] method = {-1};
        methodView.setOnItemClickListener((p, v, pos, id) -> {
            method[0] = pos;
            TextView note = form.findViewById(R.id.pr_method_note);
            note.setText(methods[pos].examples());
            note.setVisibility(View.VISIBLE);
        });

        AutoCompleteTextView sevView = form.findViewById(R.id.pr_severity);
        sevView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, PestRecord.SEVERITY));
        sevView.setText(PestRecord.SEVERITY[0], false);
        int[] severity = {0};
        sevView.setOnItemClickListener((p, v, pos, id) -> severity[0] = pos);

        int t = treat ? View.VISIBLE : View.GONE, o = treat ? View.GONE : View.VISIBLE;
        form.findViewById(R.id.pr_method_layout).setVisibility(t);
        form.findViewById(R.id.pr_treatment_layout).setVisibility(t);
        form.findViewById(R.id.pr_severity_layout).setVisibility(o);
        form.findViewById(R.id.pr_counts).setVisibility(o);
        form.findViewById(R.id.pr_counts_note).setVisibility(o);

        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(treat ? "Add treatment" : "Add scouting record")
                .setView(form)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            PestRecord r = new PestRecord();
            r.kind = kind;
            r.locationId = data.location.id;
            r.batchId = crop[0] > 0 ? data.crops.get(crop[0] - 1).batchId : null;
            r.day = day[0];
            String typed = problemView.getText().toString().trim();
            PlantProblem p = byName(typed);
            r.problemName = p != null ? p.name : typed;
            r.problemCode = p != null ? p.code : (code != null && typed.equalsIgnoreCase(name) ? code : null);
            if (treat) {
                r.method = method[0] >= 0 ? methods[method[0]] : null;
                r.treatment = text(form, R.id.pr_treatment);
            } else {
                r.severity = severity[0];
                r.incidencePct = Formats.parse(((EditText) form.findViewById(R.id.pr_incidence)).getText());
                r.count = Formats.parse(((EditText) form.findViewById(R.id.pr_count)).getText());
            }
            r.notes = text(form, R.id.pr_notes);
            Object[] map = {"date", R.id.pr_date_layout, "pest or disease", R.id.pr_problem_layout,
                    "Severity", R.id.pr_severity_layout, "Plants affected", R.id.pr_counts_err, "count", R.id.pr_counts_err,
                    "kind of treatment", R.id.pr_method_layout, "Describe", R.id.pr_treatment_layout};
            String err = PestRules.validate(r, Formats.todayEpochDay());
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addPestRecord(r, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) {
                    d.dismiss();
                    toast(treat ? "Treatment saved." : "Scouting record saved.");
                    load();
                }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), map); }
            });
        });
    }

    private PlantProblem byName(String typed) {
        String s = typed.trim();
        for (PlantProblem p : lib.problems) if (p.name.equalsIgnoreCase(s)) return p;
        return null;
    }

    private static String text(View form, int id) {
        CharSequence s = ((EditText) form.findViewById(id)).getText();
        String t = s == null ? "" : s.toString().trim();
        return t.isEmpty() ? null : t;
    }
}
