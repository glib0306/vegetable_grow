package com.vgi.feature.soil;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.LineChartView;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.Fertilizer;
import com.vgi.domain.models.FertilizerApplication;
import com.vgi.domain.models.GrowingMedium;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.SoilOverview;
import com.vgi.domain.models.SoilTest;
import com.vgi.domain.models.SoilTexture;
import com.vgi.domain.usecases.FertilizerRules;
import com.vgi.domain.usecases.SoilRules;

import java.util.ArrayList;
import java.util.List;

/** FR-019 soil and growing media, FR-020 fertilizer inventory, applications, schedules and calculations. */
public class SoilFragment extends Fragment {

    private static final String ARG_LOCATION = "location";
    private static final String[] NUTRIENTS = {"N (nitrogen)", "P2O5 (phosphate)", "K2O (potash)"};
    private static final String[] DRAINAGE_CODES = {null, "GOOD", "MODERATE", "POOR"};
    private static final String[] DRAINAGE_LABELS = {"Not recorded", "Drains well", "Drains slowly", "Waterlogs"};

    private View root;
    private VgiRepository repo;
    private SoilOverview data;
    private Long locationId;
    private int calcProduct, calcNutrient;
    private boolean areaFilled;

    public static SoilFragment of(long locationId) {
        SoilFragment f = new SoilFragment();
        Bundle b = new Bundle();
        b.putLong(ARG_LOCATION, locationId);
        f.setArguments(b);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_soil, container, false);
        repo = ServiceLocator.repository(requireContext());
        if (getArguments() != null && getArguments().containsKey(ARG_LOCATION)) locationId = getArguments().getLong(ARG_LOCATION);

        root.findViewById(R.id.sf_add_test).setOnClickListener(v -> showSoilTest());
        root.findViewById(R.id.sf_add_app).setOnClickListener(v -> showApplication(false));
        root.findViewById(R.id.sf_plan_app).setOnClickListener(v -> showApplication(true));
        root.findViewById(R.id.sf_add_product).setOnClickListener(v -> showProduct(null));

        AutoCompleteTextView nutrient = root.findViewById(R.id.sf_calc_nutrient);
        nutrient.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, NUTRIENTS));
        nutrient.setText(NUTRIENTS[0], false);
        nutrient.setOnItemClickListener((p, v, pos, id) -> { calcNutrient = pos; calculate(); });
        Ui.onChange(this::calculate, root.findViewById(R.id.sf_calc_target), root.findViewById(R.id.sf_calc_area));
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadSoil(locationId, new VgiRepository.Callback<SoilOverview>() {
            @Override public void onResult(SoilOverview value) {
                if (root == null) return;
                data = value;
                if (value.location != null) locationId = value.location.id;
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- formatting

    /** Up to {@code max} decimals, without padding zeros. */
    static String num(double v, int max) {
        return Formats.compact(v, max);
    }

    private static String grams(double g) {
        return g >= 1000 ? num(g / 1000, 2) + " kg" : num(g, 0) + " g";
    }

    // ---------------------------------------------------------------- binding

    private void bind() {
        bindLocation();
        bindSoil();
        bindApplications();
        bindProducts();
        calculate();
    }

    private void bindLocation() {
        AutoCompleteTextView loc = root.findViewById(R.id.sf_location);
        TextView crops = root.findViewById(R.id.sf_crops);
        List<String> labels = new ArrayList<>();
        for (Location l : data.locations) labels.add(l.name + " · " + l.environment.getDisplayName());
        loc.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        loc.setOnItemClickListener((p, v, pos, id) -> {
            locationId = data.locations.get(pos).id;
            areaFilled = false;
            load();
        });
        boolean has = data.location != null;
        root.findViewById(R.id.sf_actions).setAlpha(has ? 1f : 0.4f);
        if (!has) {
            loc.setText("", false);
            crops.setText("Add a location in Farm first. Soil tests and fertilizer records belong to a location.");
            return;
        }
        loc.setText(labels.get(data.locations.indexOf(data.location)), false);
        StringBuilder b = new StringBuilder(Formats.area(requireContext(), data.location.areaM2));
        if (data.crops.isEmpty()) b.append(" · no crop growing here");
        else {
            b.append(" · growing: ");
            for (int i = 0; i < data.crops.size(); i++) b.append(i > 0 ? ", " : "").append(data.crops.get(i).name);
        }
        crops.setText(b);
    }

    private void bindSoil() {
        LinearLayout latest = root.findViewById(R.id.sf_latest), findings = root.findViewById(R.id.sf_findings),
                tests = root.findViewById(R.id.sf_tests);
        latest.removeAllViews();
        findings.removeAllViews();
        tests.removeAllViews();
        boolean any = !data.tests.isEmpty();
        root.findViewById(R.id.sf_tests_title).setVisibility(data.tests.size() > 1 ? View.VISIBLE : View.GONE);
        if (!any) {
            latest.addView(caption(data.location == null ? "No location yet."
                    : "No tests yet. Add the results of a soil kit, a meter reading or a lab report."));
            root.findViewById(R.id.sf_chart).setVisibility(View.GONE);
            root.findViewById(R.id.sf_chart_title).setVisibility(View.GONE);
            return;
        }
        SoilTest t = data.tests.get(0);
        latest.addView(caption("Latest test · " + Formats.date(t.day)));
        values(latest, t);
        for (SoilRules.Finding f : SoilRules.assess(t, data.crops)) finding(findings, f);

        // pH history, oldest first.
        List<SoilTest> withPh = new ArrayList<>();
        for (int i = data.tests.size() - 1; i >= 0; i--) if (!Double.isNaN(data.tests.get(i).ph)) withPh.add(data.tests.get(i));
        boolean chart = withPh.size() >= 2;
        root.findViewById(R.id.sf_chart).setVisibility(chart ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.sf_chart_title).setVisibility(chart ? View.VISIBLE : View.GONE);
        if (chart) {
            long[] days = new long[withPh.size()];
            float[] ph = new float[withPh.size()];
            for (int i = 0; i < days.length; i++) {
                days[i] = withPh.get(i).day;
                ph[i] = (float) withPh.get(i).ph;
            }
            ((LineChartView) root.findViewById(R.id.sf_chart)).setData(days, ph, "pH");
        }

        if (data.tests.size() > 1) {
            for (SoilTest x : data.tests) {
                List<String> parts = new ArrayList<>();
                if (!Double.isNaN(x.ph)) parts.add("pH " + num(x.ph, 1));
                if (!Double.isNaN(x.ec)) parts.add("EC " + num(x.ec, 2));
                if (!Double.isNaN(x.organicMatterPct)) parts.add("OM " + num(x.organicMatterPct, 1) + " %");
                String sub = Formats.date(x.day) + (x.texture != null ? " · " + x.texture.label() : "");
                View row = row(tests, R.drawable.ic_grid, R.drawable.bg_tile_gold, x.medium.label(), sub, join(parts));
                row.setOnClickListener(v -> showTestDetail(x));
                row.setOnLongClickListener(v -> { confirmDeleteTest(x); return true; });
            }
        } else {
            latest.setOnLongClickListener(v -> { confirmDeleteTest(t); return true; });
        }
    }

    private static String join(List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }

    /** Key-value rows for everything a test measured. */
    private void values(LinearLayout parent, SoilTest t) {
        Ui.kv(parent, R.drawable.ic_grid, "Medium", t.medium.label());
        if (t.texture != null) {
            String tex = t.texture.label();
            if (t.hasParticleSizes()) tex += " (sand " + num(t.sandPct, 1) + " · silt " + num(t.siltPct, 1) + " · clay " + num(t.clayPct, 1) + " %)";
            Ui.kv(parent, R.drawable.ic_grid, "Texture", tex);
        }
        if (!Double.isNaN(t.ph)) Ui.kv(parent, R.drawable.ic_flask, "pH", num(t.ph, 2));
        if (!Double.isNaN(t.ec)) Ui.kv(parent, R.drawable.ic_flask, "EC", num(t.ec, 2) + " dS/m");
        if (!Double.isNaN(t.moisturePct)) Ui.kv(parent, R.drawable.ic_drop, "Moisture", num(t.moisturePct, 1) + " %");
        if (!Double.isNaN(t.organicMatterPct)) Ui.kv(parent, R.drawable.ic_leaf, "Organic matter", num(t.organicMatterPct, 1) + " %");
        if (t.hasNutrients()) {
            Ui.kv(parent, R.drawable.ic_flask, "N · P · K (ppm)", num(t.nPpm, 1) + " · " + num(t.pPpm, 1) + " · " + num(t.kPpm, 1));
        }
        if (t.drainage != null) Ui.kv(parent, R.drawable.ic_drop, "Drainage", SoilTest.drainageLabel(t.drainage));
        if (t.notes != null && !t.notes.trim().isEmpty()) Ui.kv(parent, R.drawable.ic_info, "Notes", t.notes.trim());
    }

    private void finding(LinearLayout parent, SoilRules.Finding f) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.item_finding, parent, false);
        ImageView i = v.findViewById(R.id.f_icon);
        switch (f.level) {
            case GOOD: i.setImageResource(R.drawable.ic_check); i.setBackgroundResource(R.drawable.bg_tile_green); break;
            case INFO: i.setImageResource(R.drawable.ic_info); i.setBackgroundResource(R.drawable.bg_tile_blue); break;
            case WARN: i.setImageResource(R.drawable.ic_warning); i.setBackgroundResource(R.drawable.bg_tile_gold); break;
            default: i.setImageResource(R.drawable.ic_error); i.setBackgroundResource(R.drawable.bg_tile_red); break;
        }
        ((TextView) v.findViewById(R.id.f_title)).setText(f.title);
        ((TextView) v.findViewById(R.id.f_text)).setText(f.text);
        parent.addView(v);
    }

    private void bindApplications() {
        LinearLayout totals = root.findViewById(R.id.sf_totals), list = root.findViewById(R.id.sf_apps);
        totals.removeAllViews();
        list.removeAllViews();
        if (data.location == null) return;
        long today = Formats.todayEpochDay();
        double n = 0, p = 0, k = 0;
        boolean recent = false;
        for (FertilizerApplication a : data.applications) {
            if (a.planned || a.day < today - 365) continue;
            recent = true;
            n += FertilizerRules.nutrientGrams(a.quantityKg, a.nPct);
            p += FertilizerRules.nutrientGrams(a.quantityKg, a.p2o5Pct);
            k += FertilizerRules.nutrientGrams(a.quantityKg, a.k2oPct);
        }
        if (data.applications.isEmpty()) {
            totals.addView(caption("No fertilizer recorded or planned here yet."));
        } else if (recent) {
            double area = data.location.areaM2;
            totals.addView(caption("Applied in the last 12 months" + (area > 0 ? " (per m² in brackets)" : "")));
            // Only nutrients that were actually applied.
            if (n > 0) Ui.kv(totals, R.drawable.ic_flask, "N", grams(n) + perM2(n, area));
            if (p > 0) Ui.kv(totals, R.drawable.ic_flask, "P2O5 (P " + grams(p * FertilizerRules.P_PER_P2O5) + ")", grams(p) + perM2(p, area));
            if (k > 0) Ui.kv(totals, R.drawable.ic_flask, "K2O (K " + grams(k * FertilizerRules.K_PER_K2O) + ")", grams(k) + perM2(k, area));
            if (n + p + k == 0) totals.addView(caption("The products applied contain no N, P2O5 or K2O by their labels."));
        }
        for (FertilizerApplication a : data.applications) {
            String crop = a.cropName != null ? " · " + a.cropName : "";
            String method = a.method != null ? " · " + a.method.label() : "";
            View row;
            if (a.planned) {
                boolean overdue = a.day < today;
                row = row(list, R.drawable.ic_calendar, overdue ? R.drawable.bg_tile_red : R.drawable.bg_tile_blue,
                        "Planned · " + a.fertilizerName, (overdue ? "Overdue since " : "Due ") + Formats.date(a.day) + crop + method,
                        num(a.quantityKg, 2) + " kg");
                row.setOnClickListener(v -> planActions(a));
            } else {
                row = row(list, R.drawable.ic_flask, R.drawable.bg_tile_green, a.fertilizerName,
                        Formats.date(a.day) + crop + method, num(a.quantityKg, 2) + " kg");
                row.setOnClickListener(v -> showApplicationDetail(a));
            }
            row.setOnLongClickListener(v -> { confirmDeleteApplication(a); return true; });
        }
    }

    private static String perM2(double grams, double area) {
        return area > 0 ? " (" + num(grams / area, 1) + " g)" : "";
    }

    private void bindProducts() {
        LinearLayout list = root.findViewById(R.id.sf_products);
        list.removeAllViews();
        if (data.products.isEmpty()) {
            list.addView(caption("No products yet. Add the fertilizers you use with the grade from their label."));
        }
        for (Fertilizer f : data.products) {
            String sub = (f.organic ? "Organic" : "Mineral")
                    + (f.micronutrients != null && !f.micronutrients.trim().isEmpty() ? " · " + f.micronutrients.trim() : "");
            View row = row(list, R.drawable.ic_box, f.organic ? R.drawable.bg_tile_green : R.drawable.bg_tile_purple,
                    f.name + " " + f.grade(), sub, f.tracksStock() ? num(f.stockKg, 2) + " kg" : "Stock not tracked");
            row.setOnClickListener(v -> productActions(f));
            row.setOnLongClickListener(v -> { confirmDeleteProduct(f); return true; });
        }
        AutoCompleteTextView product = root.findViewById(R.id.sf_calc_product);
        List<String> names = new ArrayList<>();
        for (Fertilizer f : data.products) names.add(f.name + " " + f.grade());
        product.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        if (calcProduct >= names.size()) calcProduct = 0;
        product.setText(names.isEmpty() ? "" : names.get(calcProduct), false);
        product.setOnItemClickListener((p, v, pos, id) -> { calcProduct = pos; calculate(); });
        EditText area = root.findViewById(R.id.sf_calc_area);
        if (!areaFilled && data.location != null && data.location.areaM2 > 0) {
            areaFilled = true;
            Ui.setNumber(area, data.location.areaM2);
        }
    }

    private void calculate() {
        if (root == null || data == null) return;
        TextView out = root.findViewById(R.id.sf_calc_result);
        if (data.products.isEmpty()) {
            out.setText("Add a product to the inventory to use the calculator.");
            return;
        }
        Fertilizer f = data.products.get(calcProduct);
        double target = Formats.parse(((EditText) root.findViewById(R.id.sf_calc_target)).getText());
        double area = Formats.parse(((EditText) root.findViewById(R.id.sf_calc_area)).getText());
        double[] pct = {f.nPct, f.p2o5Pct, f.k2oPct};
        String[] names = {"N", "P2O5", "K2O"};
        if (!(pct[calcNutrient] > 0)) {
            out.setText(f.name + " contains no " + names[calcNutrient] + ". Choose another product or nutrient.");
            return;
        }
        if (!(target > 0) || !(area > 0)) {
            out.setText("Enter a target rate and an area.");
            return;
        }
        double kg = FertilizerRules.productKgFor(target, area, pct[calcNutrient]);
        StringBuilder b = new StringBuilder("Use " + (kg < 1 ? num(kg * 1000, 0) + " g" : num(kg, 2) + " kg") + " of " + f.name
                + " (" + num(kg * 1000 / area, 1) + " g/m²).");
        List<String> also = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            if (i != calcNutrient && pct[i] > 0) also.add(names[i] + " " + num(FertilizerRules.nutrientGrams(kg, pct[i]) / area, 1) + " g/m²");
        }
        if (!also.isEmpty()) b.append("\nIt also supplies ").append(join(also)).append(".");
        if (f.tracksStock() && kg > f.stockKg) b.append("\nThat is more than the ").append(num(f.stockKg, 2)).append(" kg in stock.");
        out.setText(b);
    }

    // ---------------------------------------------------------------- rows

    private View row(LinearLayout parent, int icon, int bg, String title, String subtitle, String value) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.item_ledger_row, parent, false);
        ImageView i = v.findViewById(R.id.row_icon);
        i.setImageResource(icon);
        i.setBackgroundResource(bg);
        ((TextView) v.findViewById(R.id.row_title)).setText(title);
        ((TextView) v.findViewById(R.id.row_subtitle)).setText(subtitle);
        ((TextView) v.findViewById(R.id.row_value)).setText(value);
        parent.addView(v);
        return v;
    }

    private TextView caption(String text) {
        TextView t = new TextView(requireContext(), null, 0, R.style.VGI_Caption);
        t.setText(text);
        t.setPadding(0, Ui.dp(requireContext(), 4), 0, Ui.dp(requireContext(), 4));
        return t;
    }

    // ---------------------------------------------------------------- detail and delete

    private void showTestDetail(SoilTest t) {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(requireContext(), 20);
        box.setPadding(pad, Ui.dp(requireContext(), 8), pad, 0);
        values(box, t);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Test of " + Formats.date(t.day))
                .setView(box)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.delete, (d, w) -> confirmDeleteTest(t))
                .show();
    }

    private void confirmDeleteTest(SoilTest t) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete the test of " + Formats.date(t.day) + "? This cannot be undone.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteSoilTest(t.id, done("Test deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private VgiRepository.Callback<Boolean> done(String message) {
        return new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean value) { toast(message); load(); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        };
    }

    private String supplies(double kg, double n, double p, double k) {
        List<String> parts = new ArrayList<>();
        if (n > 0) parts.add("N " + grams(FertilizerRules.nutrientGrams(kg, n)));
        if (p > 0) parts.add("P2O5 " + grams(FertilizerRules.nutrientGrams(kg, p)));
        if (k > 0) parts.add("K2O " + grams(FertilizerRules.nutrientGrams(kg, k)));
        return parts.isEmpty() ? "No N, P2O5 or K2O (by its label)." : "Supplies " + join(parts) + ".";
    }

    private void showApplicationDetail(FertilizerApplication a) {
        String msg = Formats.date(a.day) + " · " + num(a.quantityKg, 2) + " kg at " + a.locationName
                + (a.cropName != null ? " for " + a.cropName : "")
                + (a.method != null ? "\nMethod: " + a.method.label() : "")
                + "\n" + supplies(a.quantityKg, a.nPct, a.p2o5Pct, a.k2oPct)
                + (a.notes != null && !a.notes.trim().isEmpty() ? "\n" + a.notes.trim() : "");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(a.fertilizerName)
                .setMessage(msg)
                .setPositiveButton(R.string.ok, null)
                .setNeutralButton(R.string.delete, (d, w) -> confirmDeleteApplication(a))
                .show();
    }

    private void planActions(FertilizerApplication a) {
        String[] items = {"Mark as done today", "Delete plan"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Planned · " + a.fertilizerName + ", " + num(a.quantityKg, 2) + " kg")
                .setItems(items, (d, which) -> {
                    if (which == 0) repo.completeFertilizer(a.id, done("Marked as done."));
                    else confirmDeleteApplication(a);
                })
                .show();
    }

    private void confirmDeleteApplication(FertilizerApplication a) {
        String msg = a.planned ? "Delete this planned application?"
                : "Delete this application of " + a.fertilizerName + "? Its " + num(a.quantityKg, 2)
                + " kg go back into stock if stock is tracked.";
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(msg)
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteFertilizerApplication(a.id, done("Deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void productActions(Fertilizer f) {
        String[] items = {f.tracksStock() ? "Add stock…" : "Start tracking stock…", "Delete product"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(f.name + " " + f.grade())
                .setItems(items, (d, which) -> {
                    if (which == 0) showStock(f);
                    else confirmDeleteProduct(f);
                })
                .show();
    }

    private void confirmDeleteProduct(Fertilizer f) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete " + f.name + " from the inventory? Past applications keep their record.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteFertilizer(f.id, done("Product deleted.")))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- dialogs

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

    private static double field(View form, int id) {
        return Formats.parse(((EditText) form.findViewById(id)).getText());
    }

    private static String text(View form, int id) {
        CharSequence s = ((EditText) form.findViewById(id)).getText();
        String t = s == null ? "" : s.toString().trim();
        return t.isEmpty() ? null : t;
    }

    private static void showError(View form, String msg, Object... keywordThenViewId) {
        Ui.formError(form, msg, keywordThenViewId);
    }

    private void showSoilTest() {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_soil_test, null);
        GrowingMedium[] media = GrowingMedium.values();
        List<String> mediaLabels = new ArrayList<>();
        for (GrowingMedium m : media) mediaLabels.add(m.label());
        // Start with the medium of the last test here, or what the environment suggests.
        GrowingMedium start = !data.tests.isEmpty() ? data.tests.get(0).medium
                : data.location.environment.isSoilless() ? GrowingMedium.NUTRIENT_SOLUTION
                : data.location.environment.isContainerBased() ? GrowingMedium.POTTING_MIX : GrowingMedium.SOIL;
        GrowingMedium[] medium = {start};

        AutoCompleteTextView mediumView = form.findViewById(R.id.st_medium);
        mediumView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, mediaLabels));
        mediumView.setText(start.label(), false);

        List<String> texLabels = new ArrayList<>();
        texLabels.add("Not known");
        for (SoilTexture t : SoilTexture.values()) texLabels.add(t.label());
        AutoCompleteTextView texView = form.findViewById(R.id.st_texture);
        texView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, texLabels));
        texView.setText(texLabels.get(0), false);
        int[] tex = {0};
        texView.setOnItemClickListener((p, v, pos, id) -> tex[0] = pos);

        AutoCompleteTextView drainView = form.findViewById(R.id.st_drainage);
        drainView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, DRAINAGE_LABELS));
        drainView.setText(DRAINAGE_LABELS[0], false);
        int[] drain = {0};
        drainView.setOnItemClickListener((p, v, pos, id) -> drain[0] = pos);

        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.st_date_layout), form.findViewById(R.id.st_date), day);

        Runnable fit = () -> {
            boolean soil = medium[0].isSoil(), solution = medium[0].isSolution();
            int s = soil ? View.VISIBLE : View.GONE;
            form.findViewById(R.id.st_texture_layout).setVisibility(s);
            form.findViewById(R.id.st_psd_note).setVisibility(s);
            form.findViewById(R.id.st_psd).setVisibility(s);
            form.findViewById(R.id.st_om_layout).setVisibility(s);
            form.findViewById(R.id.st_moisture_layout).setVisibility(solution ? View.GONE : View.VISIBLE);
            // Moisture fills the row alone when organic matter (soil only) is hidden.
            ((LinearLayout.LayoutParams) form.findViewById(R.id.st_moisture_layout).getLayoutParams())
                    .setMarginEnd(soil ? Ui.dp(requireContext(), 6) : 0);
            form.findViewById(R.id.st_drainage_layout).setVisibility(solution ? View.GONE : View.VISIBLE);
            ((TextInputLayout) form.findViewById(R.id.st_ec_layout)).setHint(soil ? "EC (dS/m)" : "EC (mS/cm)");
            ((TextView) form.findViewById(R.id.st_ec_note)).setText(soil
                    ? "Soil EC classes assume a saturated-paste reading. 1 dS/m = 1 mS/cm."
                    : "1 mS/cm = 1 dS/m. Some meters show µS/cm: divide by 1000.");
        };
        mediumView.setOnItemClickListener((p, v, pos, id) -> { medium[0] = media[pos]; fit.run(); });
        fit.run();

        AlertDialog d = dialog("Soil or medium test", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            SoilTest t = new SoilTest();
            t.locationId = data.location.id;
            t.day = day[0];
            t.medium = medium[0];
            boolean soil = t.medium.isSoil(), solution = t.medium.isSolution();
            t.texture = soil && tex[0] > 0 ? SoilTexture.values()[tex[0] - 1] : null;
            if (soil) {
                t.sandPct = field(form, R.id.st_sand);
                t.siltPct = field(form, R.id.st_silt);
                t.clayPct = field(form, R.id.st_clay);
                t.organicMatterPct = field(form, R.id.st_om);
            }
            t.ph = field(form, R.id.st_ph);
            t.ec = field(form, R.id.st_ec);
            if (!solution) {
                t.moisturePct = field(form, R.id.st_moisture);
                t.drainage = DRAINAGE_CODES[drain[0]];
            }
            t.nPpm = field(form, R.id.st_n);
            t.pPpm = field(form, R.id.st_p);
            t.kPpm = field(form, R.id.st_k);
            t.notes = text(form, R.id.st_notes);
            Object[] map = {"date", R.id.st_date_layout, "Sand", R.id.st_psd_err, "sand", R.id.st_psd_err,
                    "pH", R.id.st_phec_err, "EC", R.id.st_phec_err, "Moisture", R.id.st_mo_err,
                    "Organic", R.id.st_mo_err, "Nutrient", R.id.st_npk_err};
            String err = SoilRules.validate(t, Formats.todayEpochDay());
            showError(form, err, map);
            if (err != null) return;
            repo.addSoilTest(t, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) { d.dismiss(); toast("Test saved."); load(); }
                @Override public void onError(Exception e) { showError(form, e.getMessage(), map); }
            });
        });
    }

    private void showApplication(boolean planned) {
        if (data == null || data.location == null) {
            toast("Add a location in Farm first.");
            return;
        }
        if (data.products.isEmpty()) {
            toast("Add the product to the inventory first.");
            showProduct(() -> showApplication(planned));
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_fertilizer, null);
        List<String> names = new ArrayList<>();
        for (Fertilizer f : data.products) names.add(f.name + " " + f.grade());
        AutoCompleteTextView productView = form.findViewById(R.id.fa_product);
        productView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        int[] product = {Math.min(calcProduct, names.size() - 1)};
        productView.setText(names.get(product[0]), false);

        List<String> crops = new ArrayList<>();
        crops.add("Whole location");
        for (SoilOverview.Crop c : data.crops) crops.add(c.name);
        AutoCompleteTextView cropView = form.findViewById(R.id.fa_crop);
        cropView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, crops));
        int[] crop = {data.crops.size() == 1 ? 1 : 0};
        cropView.setText(crops.get(crop[0]), false);
        cropView.setOnItemClickListener((p, v, pos, id) -> crop[0] = pos);
        form.findViewById(R.id.fa_crop_layout).setVisibility(data.crops.isEmpty() ? View.GONE : View.VISIBLE);

        FertilizerApplication.Method[] methods = FertilizerApplication.Method.values();
        List<String> methodLabels = new ArrayList<>();
        methodLabels.add("Not recorded");
        for (FertilizerApplication.Method m : methods) methodLabels.add(m.label());
        AutoCompleteTextView methodView = form.findViewById(R.id.fa_method);
        methodView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, methodLabels));
        int[] method = {data.location.environment.isSoilless() ? 1 + FertilizerApplication.Method.SOLUTION.ordinal() : 0};
        methodView.setText(methodLabels.get(method[0]), false);
        methodView.setOnItemClickListener((p, v, pos, id) -> method[0] = pos);

        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.fa_date_layout), form.findViewById(R.id.fa_date), day, planned);
        ((TextInputLayout) form.findViewById(R.id.fa_date_layout)).setHint(planned ? "Planned for" : "Date");

        TextView info = form.findViewById(R.id.fa_product_info), supplies = form.findViewById(R.id.fa_supplies);
        Runnable refresh = () -> {
            Fertilizer f = data.products.get(product[0]);
            info.setText((f.organic ? "Organic" : "Mineral") + " · " + (f.tracksStock()
                    ? num(f.stockKg, 2) + " kg in stock" + (planned ? " (taken when the plan is marked done)" : "")
                    : "stock not tracked"));
            double kg = field(form, R.id.fa_qty);
            supplies.setVisibility(kg > 0 ? View.VISIBLE : View.GONE);
            if (kg > 0) {
                double area = data.location.areaM2;
                supplies.setText(supplies(kg, f.nPct, f.p2o5Pct, f.k2oPct)
                        + (area > 0 ? " " + num(kg * 1000 / area, 1) + " g of product per m² of " + data.location.name + "." : ""));
            }
        };
        productView.setOnItemClickListener((p, v, pos, id) -> { product[0] = pos; refresh.run(); });
        Ui.onChange(refresh, form.findViewById(R.id.fa_qty));
        refresh.run();

        AlertDialog d = dialog(planned ? "Plan fertilizer" : "Record fertilizer", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Fertilizer f = data.products.get(product[0]);
            double kg = field(form, R.id.fa_qty);
            Object[] map = {"date", R.id.fa_date_layout, "Plan", R.id.fa_date_layout, "amount", R.id.fa_qty_layout,
                    "stock", R.id.fa_qty_layout};
            String err = FertilizerRules.application(kg, day[0], Formats.todayEpochDay(), planned, f.stockKg);
            showError(form, err, map);
            if (err != null) return;
            Long batch = crop[0] > 0 ? data.crops.get(crop[0] - 1).batchId : null;
            repo.recordFertilizer(f.id, data.location.id, batch, planned, day[0], kg,
                    method[0] > 0 ? methods[method[0] - 1] : null, text(form, R.id.fa_notes),
                    new VgiRepository.Callback<Long>() {
                        @Override public void onResult(Long value) {
                            d.dismiss();
                            calcProduct = product[0];
                            toast(planned ? "Plan saved." : "Application saved.");
                            load();
                        }
                        @Override public void onError(Exception e) { showError(form, e.getMessage(), map); }
                    });
        });
    }

    /** @param then runs after the product is saved (to continue a flow that needed one), may be null. */
    private void showProduct(@Nullable Runnable then) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_product, null);
        String[] kinds = {"Mineral (synthetic)", "Organic"};
        AutoCompleteTextView kind = form.findViewById(R.id.fp_kind);
        kind.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, kinds));
        kind.setText(kinds[0], false);
        int[] k = {0};
        kind.setOnItemClickListener((p, v, pos, id) -> k[0] = pos);

        AlertDialog d = dialog("Add fertilizer product", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Fertilizer f = new Fertilizer();
            f.name = text(form, R.id.fp_name);
            f.organic = k[0] == 1;
            f.nPct = zero(field(form, R.id.fp_n));
            f.p2o5Pct = zero(field(form, R.id.fp_p));
            f.k2oPct = zero(field(form, R.id.fp_k));
            f.micronutrients = text(form, R.id.fp_micro);
            f.stockKg = field(form, R.id.fp_stock);
            Object[] map = {"name", R.id.fp_name_layout, "percentages", R.id.fp_npk_err, "together", R.id.fp_npk_err,
                    "Stock", R.id.fp_stock_layout};
            String err = FertilizerRules.product(f.name, f.nPct, f.p2o5Pct, f.k2oPct, f.stockKg);
            showError(form, err, map);
            if (err != null) return;
            repo.addFertilizer(f, new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long value) {
                    d.dismiss();
                    toast("Product saved.");
                    repo.loadSoil(locationId, new VgiRepository.Callback<SoilOverview>() {
                        @Override public void onResult(SoilOverview o) {
                            if (root == null) return;
                            data = o;
                            for (int i = 0; i < o.products.size(); i++) if (o.products.get(i).id == value) calcProduct = i;
                            bind();
                            if (then != null) then.run();
                        }
                    });
                }
                @Override public void onError(Exception e) { showError(form, e.getMessage(), map); }
            });
        });
    }

    /** A nutrient left empty on the label form means 0 %. */
    private static double zero(double v) { return Double.isNaN(v) ? 0 : v; }

    private void showStock(Fertilizer f) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_stock, null);
        com.vgi.core.ui.Ui.moneyFields(form, R.id.fs_cost_layout);
        ((TextView) form.findViewById(R.id.fs_info)).setText(f.tracksStock()
                ? f.name + ": " + num(f.stockKg, 2) + " kg in stock."
                : f.name + ": stock is not tracked yet. The amount you enter becomes the stock on hand.");
        AlertDialog d = dialog(f.tracksStock() ? "Add stock" : "Start tracking stock", form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double kg = field(form, R.id.fs_kg), cost = field(form, R.id.fs_cost);
            Object[] map = {"amount", R.id.fs_kg_layout, "Cost", R.id.fs_cost_layout};
            String err = FertilizerRules.addStock(kg, cost);
            showError(form, err, map);
            if (err != null) return;
            repo.addFertilizerStock(f.id, kg, cost, new VgiRepository.Callback<Boolean>() {
                @Override public void onResult(Boolean value) {
                    d.dismiss();
                    toast(cost > 0 ? "Stock added and the cost saved as an expense." : "Stock added.");
                    load();
                }
                @Override public void onError(Exception e) { showError(form, e.getMessage(), map); }
            });
        });
    }
}
