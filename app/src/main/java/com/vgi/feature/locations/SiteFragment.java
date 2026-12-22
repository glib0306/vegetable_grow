package com.vgi.feature.locations;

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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.GrowingUnit;
import com.vgi.domain.models.SiteOverview;
import com.vgi.domain.models.SiteProfile;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.SiteRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** FR-006 to FR-011 a location's site profile, growing units and crop history with rotation advice (FR-015). */
public class SiteFragment extends Fragment {

    private static final String ARG = "location";

    public static SiteFragment of(long locationId) {
        SiteFragment f = new SiteFragment();
        Bundle b = new Bundle();
        b.putLong(ARG, locationId);
        f.setArguments(b);
        return f;
    }

    private NestedScrollView root;
    private LinearLayout col;
    private VgiRepository repo;
    private SiteOverview data;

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
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadSite(requireArguments().getLong(ARG), new VgiRepository.Callback<SiteOverview>() {
            @Override public void onResult(SiteOverview o) {
                if (root == null) return;
                data = o;
                if (o == null) {
                    col.removeAllViews();
                    col.addView(Ui.caption(requireContext(), "This location no longer exists."));
                    return;
                }
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    // ---------------------------------------------------------------- screen

    private void bind() {
        col.removeAllViews();
        EnvironmentType env = data.location.environment;
        SiteProfile p = data.profile;

        LinearLayout head = card();
        title(head, data.location.name, R.drawable.ic_place);
        caption(head, env.getDisplayName() + " · " + Formats.area(requireContext(), data.location.areaM2) + " growing area");

        LinearLayout prof = card();
        title(prof, "Site Profile", R.drawable.ic_sun);
        boolean any = false;
        if (!Double.isNaN(p.sunHours)) { Ui.kv(prof, R.drawable.ic_sun, "Direct sun", Formats.compact(p.sunHours, 1) + " h a day"); any = true; }
        if (p.exposure != null) { Ui.kv(prof, R.drawable.ic_sun, "Exposure", p.exposure.label); any = true; }
        if (p.wind != null) { Ui.kv(prof, R.drawable.ic_spacing, "Wind", p.wind.label); any = true; }
        if (p.drainage != null) { Ui.kv(prof, R.drawable.ic_drop, "Drainage", p.drainage.label); any = true; }
        if (!Double.isNaN(p.waterStorageL)) { Ui.kv(prof, R.drawable.ic_drop, "Water storage", Formats.compact(p.waterStorageL, 0) + " L"); any = true; }
        double kwh = SiteRules.kwhPerDay(p);
        if (!Double.isNaN(kwh)) {
            Ui.kv(prof, R.drawable.ic_sun, "Grow lights", Formats.compact(p.lightWatts, 0) + " W × " + Formats.compact(p.lightHours, 1) + " h");
            Ui.kv(prof, R.drawable.ic_chip, "Electricity", Formats.compact(kwh, 2) + " kWh a day · " + Formats.compact(kwh * 30, 0) + " kWh in 30 days");
            if (!Double.isNaN(p.kwhPrice)) Ui.kv(prof, R.drawable.ic_coins, "Lighting cost, 30 days", Formats.money(requireContext(), kwh * 30 * p.kwhPrice));
            any = true;
        }
        if (!Double.isNaN(p.maxLoadKgM2)) { Ui.kv(prof, R.drawable.ic_warning, "Load limit (engineer)", Formats.compact(p.maxLoadKgM2, 0) + " kg/m²"); any = true; }
        if (p.notes != null) { caption(prof, p.notes); any = true; }
        if (!any) caption(prof, "Nothing recorded yet. Record sun, wind and drainage, or grow lights, to get advice for this site.");
        loadNote(prof, env);
        sunFit(prof, env, p);
        button(prof, "Edit site profile", v -> editProfile());

        if (env == EnvironmentType.OUTDOOR_FARM || env == EnvironmentType.GREENHOUSE
                || env == EnvironmentType.ROOFTOP_GARDEN || env == EnvironmentType.RESEARCH_FACILITY) {
            boundaryCard();
        }

        LinearLayout units = card();
        title(units, "Growing Units", R.drawable.ic_grid);
        if (data.units.isEmpty()) caption(units, "No units yet. Add the " + unitWords(env) + " in this location.");
        for (GrowingUnit u : data.units) {
            View row = Ui.row(units, R.drawable.ic_box, R.drawable.bg_tile_teal, u.name, describe(u), "");
            ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(3);
            row.setOnLongClickListener(v -> { confirmDelete(u); return true; });
        }
        totals(units);
        if (!data.units.isEmpty()) caption(units, "Batches, watering and readings can each name the unit they are for; "
                + "each unit above shows those that do.");
        button(units, "Add a unit", v -> addUnit());

        LinearLayout hist = card();
        title(hist, "Crop History & Rotation", R.drawable.ic_calendar);
        if (data.history.isEmpty()) caption(hist, "No batch has been planted here yet.");
        for (SiteOverview.Planting h : data.history) {
            View row = Ui.row(hist, R.drawable.ic_leaf, h.active ? R.drawable.bg_tile_green : R.drawable.bg_tile_blue,
                    h.crop, h.family + " · planted " + Formats.date(h.plantingDay) + " · " + h.plants + " plants"
                            + (h.unit == null ? "" : " · " + h.unit),
                    h.active ? "Growing" : "Closed");
            row.setOnClickListener(v -> ((MainActivity) requireActivity()).push(
                    com.vgi.feature.batch.BatchFragment.of(h.batchId), getString(R.string.title_batch)));
        }
        rotation(hist, env);
        caption(col, "Saved on this device only. Long-press a unit to delete it. Advice here is general guidance.");
    }

    private void loadNote(LinearLayout prof, EnvironmentType env) {
        if (env != EnvironmentType.ROOFTOP_GARDEN && env != EnvironmentType.APARTMENT_BALCONY) return;
        double litres = SiteRules.containerVolume(data.units);
        String text = "VGI does not check structural safety. A structural engineer must confirm what this "
                + (env == EnvironmentType.ROOFTOP_GARDEN ? "roof" : "balcony") + " can carry. Wet growing media "
                + "commonly weigh about 1 to 2 kg per litre, plus water in trays and people.";
        if (litres > 0) text += " Media in the units recorded here: " + Formats.compact(litres, 0) + " L, roughly "
                + Formats.compact(litres, 0) + "–" + Formats.compact(litres * 2, 0) + " kg when wet.";
        caption(prof, text);
    }

    private void sunFit(LinearLayout prof, EnvironmentType env, SiteProfile p) {
        if (env.isControlledClimate() && env != EnvironmentType.GREENHOUSE) return;
        if (Double.isNaN(p.sunHours)) return;
        List<VegetableSpecies> fit = SiteRules.fitsSun(data.species, p.sunHours);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(8, fit.size()); i++) b.append(i > 0 ? ", " : "").append(fit.get(i).commonName);
        caption(prof, fit.isEmpty()
                ? "None of the 30 crops is listed as growing with " + Formats.compact(p.sunHours, 1) + " h of sun; add grow lights or choose a sunnier spot."
                : fit.size() + " of the 30 crops " + (fit.size() == 1 ? "needs" : "need") + " no more than " + Formats.compact(p.sunHours, 1) + " h of sun"
                + (fit.size() > 8 ? ", for example " : ": ") + b + ". Check each in Tools → Crop Suitability.");
    }

    private void totals(LinearLayout units) {
        if (data.units.isEmpty()) return;
        double foot = SiteRules.footprint(data.units), grow = SiteRules.growingArea(data.units),
                vol = SiteRules.containerVolume(data.units);
        StringBuilder b = new StringBuilder();
        if (foot > 0) {
            b.append("Units cover ").append(Formats.compact(foot, 1)).append(" m² of the location's ")
                    .append(Formats.compact(data.location.areaM2, 1)).append(" m²");
            if (grow > foot * 1.001) b.append("; with rack levels that is ").append(Formats.compact(grow, 1))
                    .append(" m² of growing surface, ").append(Formats.compact(grow / Math.max(foot, 1e-9), 1))
                    .append("× the floor they stand on");
            b.append(". ");
            if (foot > data.location.areaM2 * 1.001) b.append("That is more than the location's area: check the sizes. ");
        }
        if (vol > 0) b.append("Container and tray volume: ").append(Formats.compact(vol, 0)).append(" L.");
        caption(units, b.toString().trim());
    }

    private void rotation(LinearLayout hist, EnvironmentType env) {
        if (!SiteRules.rotationApplies(env)) {
            caption(hist, "Crop rotation is not needed here: containers and soilless systems start with fresh mix or "
                    + "solution. Replace or refresh the mix each season instead.");
            return;
        }
        Map<String, Long> recent = SiteRules.recentFamilies(data.history, Formats.todayEpochDay());
        if (recent.isEmpty()) {
            caption(hist, "No plant family has grown here in the last " + SiteRules.ROTATION_YEARS + " years, so any crop fits the rotation.");
            return;
        }
        StringBuilder b = new StringBuilder("Rotation: keep these families away from this soil for "
                + SiteRules.ROTATION_YEARS + " years after they grew here: ");
        int i = 0;
        for (Map.Entry<String, Long> e : recent.entrySet()) {
            b.append(i++ > 0 ? "; " : "").append(e.getKey()).append(" until ")
                    .append(Formats.date(e.getValue() + SiteRules.ROTATION_YEARS * 365L));
        }
        b.append(". Planting a batch here warns you when a crop breaks this.");
        caption(hist, b.toString());
    }

    private static String describe(GrowingUnit u) {
        List<String> parts = new ArrayList<>();
        parts.add(u.kind.label);
        if (!Double.isNaN(u.lengthM)) {
            String size = Formats.compact(u.lengthM, 2) + " × " + Formats.compact(u.widthM, 2) + " m";
            if (u.quantity > 1) size = u.quantity + " × " + size;
            if (u.levels > 1) size += " × " + u.levels + " levels";
            parts.add(size + " = " + Formats.compact(u.growingAreaM2(), 1) + " m²");
        }
        if (!Double.isNaN(u.volumeL)) parts.add(u.quantity + " × " + Formats.compact(u.volumeL, 1) + " L = "
                + Formats.compact(u.totalVolumeL(), 0) + " L");
        if (u.media != null) parts.add(u.media);
        if (u.batches > 0) {
            String prod = u.batches + (u.batches == 1 ? " batch" : " batches") + (u.activeBatches > 0 ? " (" + u.activeBatches + " growing)" : "");
            if (u.marketableKg > 0) {
                prod += ", " + Formats.compact(u.marketableKg, 2) + " kg harvested";
                double area = u.growingAreaM2();
                if (!Double.isNaN(area) && area > 0) prod += " = " + Formats.compact(u.marketableKg / area, 2) + " kg/m²";
            }
            parts.add(prod);
        }
        if (u.recentWaterings > 0) parts.add("watered " + u.recentWaterings + (u.recentWaterings == 1 ? " time, " : " times, ")
                + Formats.compact(u.recentLitres, 1) + " L in the last 30 days");
        if (u.readingEntries > 0) parts.add(u.readingEntries + (u.readingEntries == 1 ? " reading entry" : " reading entries")
                + ", last " + Formats.date(u.lastReadingDay));
        return android.text.TextUtils.join(" · ", parts);
    }

    private static String unitWords(EnvironmentType env) {
        switch (env) {
            case OUTDOOR_FARM: return "fields and beds";
            case GREENHOUSE: return "zones and beds";
            case APARTMENT_BALCONY: return "containers, window sills and racks";
            case ROOFTOP_GARDEN: return "zones, raised beds and containers";
            case INDOOR_GARDEN: case VERTICAL_FARM: return "racks and trays";
            case HYDROPONICS: case AEROPONICS: return "racks, channels and trays";
            case CONTAINER_GARDEN: return "containers";
            default: return "zones, beds and racks";
        }
    }

    // ---------------------------------------------------------------- boundary (FR-006)

    private androidx.activity.result.ActivityResultLauncher<String> locationPermission;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        locationPermission = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) readGps();
                    else toast("Location access was not allowed. Type the corner's coordinates instead.");
                });
    }

    private void boundaryCard() {
        List<double[]> pts = data.boundary;
        LinearLayout card = card();
        title(card, "Field Boundary", R.drawable.ic_place);
        if (pts.isEmpty()) {
            caption(card, "No boundary yet. Walk the edge and add each corner in order with your position, or type the "
                    + "coordinates from a map. GPS works without internet; accuracy is usually 3–10 m.");
        } else {
            com.vgi.core.ui.BoundaryView view = new com.vgi.core.ui.BoundaryView(requireContext());
            view.setPoints(pts);
            card.addView(view);
            double area = com.vgi.domain.usecases.FieldGeometry.areaM2(pts),
                    perimeter = com.vgi.domain.usecases.FieldGeometry.perimeterM(pts);
            if (pts.size() >= 3) {
                Ui.kv(card, R.drawable.ic_grid, "Measured area", Formats.area(requireContext(), area)
                        + (area >= 10_000 ? " (" + Formats.compact(area / 10_000, 2) + " ha)" : ""));
                double diff = com.vgi.domain.usecases.FieldGeometry.differencePct(area, data.location.areaM2);
                if (!Double.isNaN(diff)) Ui.kv(card, R.drawable.ic_ruler, "Against the entered area",
                        (diff >= 0 ? "+" : "") + Math.round(diff) + " % of " + Formats.area(requireContext(), data.location.areaM2));
            }
            Ui.kv(card, R.drawable.ic_spacing, pts.size() >= 3 ? "Perimeter" : "Distance", Formats.compact(perimeter, 1) + " m");
            StringBuilder list = new StringBuilder(pts.size() + (pts.size() == 1 ? " corner" : " corners") + ": ");
            for (int i = 0; i < pts.size(); i++) {
                list.append(i == 0 ? "" : "; ").append(i + 1).append(" ")
                        .append(String.format(java.util.Locale.US, "%.6f, %.6f", pts.get(i)[0], pts.get(i)[1]));
            }
            caption(card, list.toString());
            if (pts.size() < 3) caption(card, "Add at least three corners to measure an area.");
            if (com.vgi.domain.usecases.FieldGeometry.selfIntersects(pts)) {
                caption(card, "⚠ Two edges cross: the corners are not in order around the field, so the area is wrong. "
                        + "Clear and add them again walking one way round.");
            }
        }
        button(card, "Add my position as the next corner", v -> {
            if (androidx.core.content.ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.ACCESS_FINE_LOCATION)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) readGps();
            else locationPermission.launch(android.Manifest.permission.ACCESS_FINE_LOCATION);
        });
        button(card, "Type a corner", v -> typeCorner());
        if (!pts.isEmpty()) {
            button(card, "Remove the last corner", v -> {
                List<double[]> n = new ArrayList<>(pts);
                n.remove(n.size() - 1);
                repo.saveBoundary(data.location.id, n, done("Corner removed.", null, null, null));
            });
            button(card, "Clear the boundary", v -> new MaterialAlertDialogBuilder(requireContext())
                    .setMessage("Delete all " + pts.size() + " corners?")
                    .setPositiveButton(R.string.delete, (d, w) -> repo.saveBoundary(data.location.id, new ArrayList<>(),
                            done("Boundary cleared.", null, null, null)))
                    .setNegativeButton(R.string.cancel, null)
                    .show());
        }
    }

    private void addCorner(double lat, double lon, String how) {
        List<double[]> n = new ArrayList<>(data.boundary);
        n.add(new double[]{lat, lon});
        Runnable save = () -> repo.saveBoundary(data.location.id, n, done("Corner " + n.size() + " added" + how + ".", null, null, null));
        if (data.boundary.isEmpty()) {
            save.run();
            return;
        }
        // A corner far from the previous one is almost always a bad GPS fix or a typing slip.
        double gap = com.vgi.domain.usecases.FieldGeometry.distanceM(data.boundary.get(data.boundary.size() - 1), new double[]{lat, lon});
        if (gap <= 2000) {
            save.run();
            return;
        }
        if (!isAdded()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Far from the last corner")
                .setMessage("This position is " + (gap >= 10_000 ? Math.round(gap / 1000) + " km" : Formats.compact(gap / 1000, 1) + " km")
                        + " from corner " + data.boundary.size() + ". It is probably a poor GPS fix or a typing slip. Add it anyway?")
                .setPositiveButton("Add anyway", (d, w) -> save.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void typeCorner() {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(requireContext(), 24);
        form.setPadding(pad, pad / 3, pad, 0);
        EditText lat = coordField(form, "Latitude, e.g. 37.566500"), lon = coordField(form, "Longitude, e.g. 126.978000");
        TextView error = Ui.caption(requireContext(), "");
        error.setTextColor(com.google.android.material.color.MaterialColors.getColor(error, com.google.android.material.R.attr.colorError));
        form.addView(error);
        AlertDialog d = dialog("Corner " + (data.boundary.size() + 1), form);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            double a = num(lat), b = num(lon);
            String err = com.vgi.domain.usecases.FieldGeometry.validatePoint(a, b);
            error.setText(err == null ? "" : err);
            if (err != null) return;
            d.dismiss();
            addCorner(a, b, "");
        });
    }

    private EditText coordField(LinearLayout form, String hint) {
        com.google.android.material.textfield.TextInputLayout l = new com.google.android.material.textfield.TextInputLayout(
                requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
        l.setHint(hint);
        com.google.android.material.textfield.TextInputEditText e = new com.google.android.material.textfield.TextInputEditText(l.getContext());
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        l.addView(e);
        form.addView(l);
        return e;
    }

    private static double num(EditText e) {
        return Formats.parse(e.getText());
    }

    /** One GPS fix, with a time limit; no network location is used. */
    @SuppressWarnings({"MissingPermission", "deprecation"})
    private void readGps() {
        android.location.LocationManager lm = (android.location.LocationManager) requireContext().getSystemService(android.content.Context.LOCATION_SERVICE);
        if (lm == null || !lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)) {
            toast("GPS is off. Turn on location in Android settings, or type the corner's coordinates.");
            return;
        }
        toast("Waiting for a GPS fix… stand still at the corner.");
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        boolean[] done = {false};
        android.location.LocationListener listener = new android.location.LocationListener() {
            @Override public void onLocationChanged(android.location.Location l) {
                if (done[0] || !isAdded()) return;
                done[0] = true;
                h.removeCallbacksAndMessages(null);
                addCorner(l.getLatitude(), l.getLongitude(), l.hasAccuracy() ? " (±" + Math.round(l.getAccuracy()) + " m)" : "");
            }
            @Override public void onStatusChanged(String p, int s, Bundle b) { }
            @Override public void onProviderEnabled(String p) { }
            @Override public void onProviderDisabled(String p) { }
        };
        lm.requestSingleUpdate(android.location.LocationManager.GPS_PROVIDER, listener, android.os.Looper.getMainLooper());
        h.postDelayed(() -> {
            if (done[0]) return;
            done[0] = true;
            lm.removeUpdates(listener);
            toast("No GPS fix within a minute. Go outside with a clear view of the sky, or type the coordinates.");
        }, 60_000);
    }

    // ---------------------------------------------------------------- dialogs

    private void editProfile() {
        EnvironmentType env = data.location.environment;
        SiteProfile p = data.profile;
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_site_profile, null);
        Ui.moneyFields(form, R.id.sp_price_layout);
        boolean outdoor = !env.isControlledClimate() || env == EnvironmentType.GREENHOUSE;
        form.findViewById(R.id.sp_outdoor).setVisibility(outdoor ? View.VISIBLE : View.GONE);
        form.findViewById(R.id.sp_lights).setVisibility(env.isControlledClimate() ? View.VISIBLE : View.GONE);
        boolean load = env == EnvironmentType.ROOFTOP_GARDEN || env == EnvironmentType.APARTMENT_BALCONY;
        form.findViewById(R.id.sp_load_group).setVisibility(load ? View.VISIBLE : View.GONE);
        ((TextView) form.findViewById(R.id.sp_load_hint)).setText("Only a figure given by a structural engineer. "
                + "VGI never estimates what a structure can carry.");

        set(form, R.id.sp_sun, p.sunHours);
        set(form, R.id.sp_water, p.waterStorageL);
        set(form, R.id.sp_watts, p.lightWatts);
        set(form, R.id.sp_hours, p.lightHours);
        set(form, R.id.sp_price, p.kwhPrice);
        set(form, R.id.sp_load, p.maxLoadKgM2);
        if (p.notes != null) ((EditText) form.findViewById(R.id.sp_notes)).setText(p.notes);
        int[] exposure = choice(form, R.id.sp_exposure, labels(SiteProfile.Exposure.values()), p.exposure);
        int[] wind = choice(form, R.id.sp_wind, labels(SiteProfile.Wind.values()), p.wind);
        int[] drainage = choice(form, R.id.sp_drainage, labels(SiteProfile.Drainage.values()), p.drainage);

        AlertDialog d = dialog("Site profile · " + data.location.name, form);
        Object[] map = {"Sun", R.id.sp_sun_layout, "storage", R.id.sp_water_layout, "power", R.id.sp_row_err,
                "Light hours", R.id.sp_row_err, "price", R.id.sp_price_layout, "load", R.id.sp_load_layout, "Notes", R.id.sp_notes_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            SiteProfile n = new SiteProfile();
            n.locationId = data.location.id;
            if (outdoor) {
                n.sunHours = num(form, R.id.sp_sun);
                n.exposure = exposure[0] < 0 ? null : SiteProfile.Exposure.values()[exposure[0]];
                n.wind = wind[0] < 0 ? null : SiteProfile.Wind.values()[wind[0]];
                n.drainage = drainage[0] < 0 ? null : SiteProfile.Drainage.values()[drainage[0]];
            }
            n.waterStorageL = num(form, R.id.sp_water);
            if (env.isControlledClimate()) {
                n.lightWatts = num(form, R.id.sp_watts);
                n.lightHours = num(form, R.id.sp_hours);
                n.kwhPrice = num(form, R.id.sp_price);
            }
            if (load) n.maxLoadKgM2 = num(form, R.id.sp_load);
            CharSequence notes = ((EditText) form.findViewById(R.id.sp_notes)).getText();
            n.notes = notes == null || notes.toString().trim().isEmpty() ? null : notes.toString().trim();
            String err = SiteRules.validate(n);
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.saveSiteProfile(n, done("Site profile saved.", d, form, map));
        });
    }

    private void addUnit() {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_growing_unit, null);
        GrowingUnit.Kind[] kinds = GrowingUnit.Kind.values();
        List<String> names = new ArrayList<>();
        for (GrowingUnit.Kind k : kinds) names.add(k.label);
        int[] kind = {defaultKind(data.location.environment).ordinal()};
        AutoCompleteTextView kindView = form.findViewById(R.id.gu_kind);
        kindView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        kindView.setText(names.get(kind[0]), false);
        Runnable refresh = () -> {
            GrowingUnit.Kind k = kinds[kind[0]];
            form.findViewById(R.id.gu_levels_layout).setVisibility(k == GrowingUnit.Kind.RACK ? View.VISIBLE : View.GONE);
            ((TextView) form.findViewById(R.id.gu_hint)).setText(k.counted
                    ? "Give the volume of one and how many; the size is optional."
                    : k == GrowingUnit.Kind.RACK ? "Give the rack's floor size and its growing levels; the growing surface is the size times the levels."
                    : "Give the length and width; litres are only for containers and trays.");
        };
        kindView.setOnItemClickListener((pa, v, pos, id) -> { kind[0] = pos; refresh.run(); });
        ((EditText) form.findViewById(R.id.gu_qty)).setText("1");
        ((EditText) form.findViewById(R.id.gu_levels)).setText("1");
        refresh.run();

        AlertDialog d = dialog("Add a growing unit", form);
        Object[] map = {"name", R.id.gu_name_layout, "Length", R.id.gu_size_err, "length", R.id.gu_size_err,
                "volume", R.id.gu_qty_err, "quantity", R.id.gu_qty_err, "Levels", R.id.gu_levels_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            GrowingUnit u = new GrowingUnit();
            u.locationId = data.location.id;
            u.kind = kinds[kind[0]];
            CharSequence nm = ((EditText) form.findViewById(R.id.gu_name)).getText();
            u.name = nm == null ? "" : nm.toString().trim();
            u.lengthM = num(form, R.id.gu_length);
            u.widthM = num(form, R.id.gu_width);
            u.volumeL = num(form, R.id.gu_volume);
            double q = num(form, R.id.gu_qty), lv = num(form, R.id.gu_levels);
            u.quantity = Double.isNaN(q) ? 1 : (int) Math.round(q);
            u.levels = u.kind == GrowingUnit.Kind.RACK && !Double.isNaN(lv) ? (int) Math.round(lv) : 1;
            CharSequence media = ((EditText) form.findViewById(R.id.gu_media)).getText();
            u.media = media == null || media.toString().trim().isEmpty() ? null : media.toString().trim();
            String err = SiteRules.validate(u);
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addGrowingUnit(u, done("Unit added.", d, form, map));
        });
    }

    private static GrowingUnit.Kind defaultKind(EnvironmentType env) {
        switch (env) {
            case OUTDOOR_FARM: return GrowingUnit.Kind.FIELD;
            case GREENHOUSE: return GrowingUnit.Kind.BED;
            case ROOFTOP_GARDEN: return GrowingUnit.Kind.RAISED_BED;
            case APARTMENT_BALCONY: case CONTAINER_GARDEN: return GrowingUnit.Kind.CONTAINER;
            case INDOOR_GARDEN: case VERTICAL_FARM: case HYDROPONICS: case AEROPONICS: return GrowingUnit.Kind.RACK;
            default: return GrowingUnit.Kind.ZONE;
        }
    }

    private void confirmDelete(GrowingUnit u) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete " + u.name + "? Batches and other records are not affected.")
                .setPositiveButton(R.string.delete, (dd, w) -> repo.deleteGrowingUnit(u.id, done("Unit deleted.", null, null, null)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---------------------------------------------------------------- helpers

    private static String[] labels(Enum<?>[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            Object v = values[i];
            out[i] = v instanceof SiteProfile.Exposure ? ((SiteProfile.Exposure) v).label
                    : v instanceof SiteProfile.Wind ? ((SiteProfile.Wind) v).label : ((SiteProfile.Drainage) v).label;
        }
        return out;
    }

    private int[] choice(View form, int id, String[] labels, @Nullable Enum<?> current) {
        int[] chosen = {current == null ? -1 : current.ordinal()};
        AutoCompleteTextView view = form.findViewById(id);
        List<String> items = new ArrayList<>();
        for (String l : labels) items.add(l);
        items.add("Not recorded");
        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, items));
        view.setText(chosen[0] < 0 ? "Not recorded" : labels[chosen[0]], false);
        view.setOnItemClickListener((pa, v, pos, i) -> chosen[0] = pos < labels.length ? pos : -1);
        return chosen;
    }

    private static void set(View form, int id, double v) {
        if (!Double.isNaN(v)) Ui.setNumber(form.findViewById(id), v);
    }

    private static double num(View form, int id) {
        return Formats.parse(((EditText) form.findViewById(id)).getText());
    }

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

    private <T> VgiRepository.Callback<T> done(String message, @Nullable AlertDialog d, @Nullable View form, Object[] map) {
        return new VgiRepository.Callback<T>() {
            @Override public void onResult(T value) {
                if (d != null) d.dismiss();
                toast(message);
                load();
            }
            @Override public void onError(Exception e) {
                if (form != null) Ui.formError(form, e.getMessage(), map);
                else toast(e.getMessage());
            }
        };
    }

    private LinearLayout card() {
        LinearLayout c = (LinearLayout) LayoutInflater.from(requireContext()).inflate(R.layout.item_section_card, col, false);
        col.addView(c);
        return c;
    }

    private void title(LinearLayout parent, String text, int icon) {
        TextView t = new TextView(requireContext(), null, 0, R.style.VGI_SectionTitle);
        t.setText(text);
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        t.setCompoundDrawablePadding(Ui.dp(requireContext(), 10));
        parent.addView(t);
    }

    private void caption(LinearLayout parent, String text) {
        parent.addView(Ui.caption(requireContext(), text));
    }

    private void button(LinearLayout parent, String text, View.OnClickListener click) {
        MaterialButton b = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(click);
        com.vgi.core.ui.EditGuard.mark(b);   // every button on this screen changes the site
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(requireContext(), 8);
        parent.addView(b, lp);
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
