package com.vgi.feature.hydro;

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
import com.vgi.domain.models.EnvMetric;
import com.vgi.domain.models.EnvReading;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.HydroOverview;
import com.vgi.domain.models.HydroSystem;
import com.vgi.domain.models.Location;
import com.vgi.domain.models.ReservoirEvent;
import com.vgi.domain.usecases.EnvRules;
import com.vgi.domain.usecases.HydroRules;
import com.vgi.feature.environment.EnvironmentFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** FR-012 / FR-013: hydroponic and aeroponic systems, reservoir log, solution status and root checks. */
public class HydroFragment extends Fragment {

    private static final EnvMetric[] SOLUTION = {EnvMetric.PH, EnvMetric.EC, EnvMetric.WATER_TEMP, EnvMetric.WATER_LEVEL};
    private static final int RECENT = 5;

    private View root;
    private VgiRepository repo;
    private HydroOverview data;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_hydro, container, false);
        repo = ServiceLocator.repository(requireContext());
        root.findViewById(R.id.hf_add).setOnClickListener(v -> showAddSystem());
        root.findViewById(R.id.hf_alerts).setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Pump and power alerts · not available yet")
                .setMessage("Alerts when a pump, mister or power supply stops need a sensor or controller connected to the "
                        + "system (FR-025, FR-026), which is not built. The SRS also requires critical safety to work without "
                        + "the phone, so use a timer with a battery backup or an alarm built into the equipment.")
                .setPositiveButton(R.string.ok, null)
                .show());
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadHydro(new VgiRepository.Callback<HydroOverview>() {
            @Override public void onResult(HydroOverview value) {
                if (root == null) return;
                data = value;
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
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

    private MainActivity main() { return (MainActivity) requireActivity(); }

    private static String litres(double l) {
        return Formats.compact(l, l < 10 ? 1 : 0) + " L";
    }

    private static int tile(EnvRules.Level level) {
        switch (level) {
            case GOOD: return R.drawable.bg_tile_green;
            case CAUTION: return R.drawable.bg_tile_gold;
            case ALERT: return R.drawable.bg_tile_red;
            default: return R.drawable.bg_tile_blue;
        }
    }

    private static View wrapRow(LinearLayout list, int icon, int bg, String title, String subtitle, String value) {
        View row = Ui.row(list, icon, bg, title, subtitle, value);
        ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(6);
        return row;
    }

    private static String eventLine(ReservoirEvent e) {
        List<String> parts = new ArrayList<>();
        if (!Double.isNaN(e.litres)) parts.add(litres(e.litres));
        if (e.recipe != null) parts.add(e.recipe);
        if (!Double.isNaN(e.phAfter)) parts.add("pH " + Formats.compact(e.phAfter, 1));
        if (!Double.isNaN(e.ecAfter)) parts.add("EC " + Formats.compact(e.ecAfter, 2));
        if (e.roots > 0) parts.add(ReservoirEvent.ROOTS[e.roots]);
        if (e.notes != null) parts.add(e.notes);
        StringBuilder b = new StringBuilder();
        for (String p : parts) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }

    // ---------------------------------------------------------------- binding

    private void bind() {
        LinearLayout list = root.findViewById(R.id.hf_systems);
        list.removeAllViews();
        if (data.systems.isEmpty()) {
            LinearLayout card = card(list);
            card.addView(Ui.caption(requireContext(), "No systems yet. Tap Add System to register an NFT, deep water, drip, "
                    + "ebb and flow, wick, Kratky or aeroponic system, then log its solution changes and root checks."));
            return;
        }
        long today = Formats.todayEpochDay();
        for (HydroSystem s : data.systems) bindSystem(card(list), s, today);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = (LinearLayout) LayoutInflater.from(requireContext()).inflate(R.layout.item_section_card, parent, false);
        parent.addView(card);
        return card;
    }

    private void bindSystem(LinearLayout card, HydroSystem s, long today) {
        StringBuilder info = new StringBuilder(s.type.label()).append(" · ").append(s.locationName)
                .append(" · ").append(litres(s.reservoirLitres));
        if (s.sites > 0) info.append(" · ").append(s.sites).append(" sites");
        if (s.type.misting && s.mistOnSec > 0) info.append("\nMisting ").append(s.mistOnSec).append(" s on, ")
                .append(s.mistOffSec).append(" s off");
        View head = wrapRow(card, R.drawable.ic_flask, s.active ? R.drawable.bg_tile_blue : R.drawable.bg_tile_purple,
                s.name, info.toString(), s.active ? "" : "Paused");
        head.setOnClickListener(v -> systemActions(s));
        head.setOnLongClickListener(v -> { confirmDelete(s); return true; });
        if (!s.active) return;

        List<ReservoirEvent> events = data.events.containsKey(s.id) ? data.events.get(s.id) : Collections.<ReservoirEvent>emptyList();
        HydroRules.Status st = HydroRules.status(s, events, today);
        wrapRow(card, R.drawable.ic_drop, tile(st.level), "Solution", st.message, "");

        Map<EnvMetric, EnvReading> latest = data.readings.get(s.locationId);
        boolean any = false;
        for (EnvMetric m : SOLUTION) {
            EnvReading r = latest == null ? null : latest.get(m);
            if (r == null) continue;
            any = true;
            EnvRules.Assessment a = EnvRules.assess(m, r.value, Collections.emptyList(), EnvironmentType.HYDROPONICS);
            boolean old = today - r.day > EnvRules.STALE_DAYS;
            wrapRow(card, m == EnvMetric.WATER_TEMP ? R.drawable.ic_thermo : R.drawable.ic_flask,
                    old ? R.drawable.bg_tile_purple : tile(a.level), m.label(),
                    "logged " + Formats.date(r.day) + (old ? " · out of date" : "") + "\n" + a.message,
                    (m == EnvMetric.PH ? Formats.number(r.value, 1) : Formats.compact(r.value, m.decimals)) + (m.unit().isEmpty() ? "" : m.unit().length() <= 3 ? " " + m.unit() : ""));
        }
        if (!any) {
            card.addView(Ui.caption(requireContext(), "No pH, EC or water temperature logged at " + s.locationName
                    + " yet. Use Log solution readings in the system's actions."));
        }
        ReservoirEvent rootCheck = HydroRules.lastRootCheck(events);
        if (rootCheck != null) {
            wrapRow(card, R.drawable.ic_leaf, rootCheck.roots >= 4 ? R.drawable.bg_tile_green
                            : rootCheck.roots == 3 ? R.drawable.bg_tile_gold : R.drawable.bg_tile_red,
                    "Roots", Formats.date(rootCheck.day) + " · " + ReservoirEvent.ROOTS[rootCheck.roots]
                            + (rootCheck.roots <= 2 ? "\nBrown, slimy roots usually mean root rot: check water temperature and "
                            + "aeration, and clean the system." : ""), rootCheck.roots + "/5");
        }
        String mist = HydroRules.mistingRemark(s);
        if (mist != null) wrapRow(card, R.drawable.ic_warning, R.drawable.bg_tile_gold, "Misting cycle", mist, "");

        int shown = 0;
        for (ReservoirEvent e : events) {
            if (shown++ == RECENT) {
                card.addView(Ui.caption(requireContext(), (events.size() - RECENT) + " older entries: see Reservoir log in the actions."));
                break;
            }
            View row = wrapRow(card, R.drawable.ic_calendar, R.drawable.bg_tile_teal, e.kind.label(),
                    Formats.date(e.day) + (eventLine(e).isEmpty() ? "" : " · " + eventLine(e)), "");
            row.setOnLongClickListener(v -> { confirmDelete(e); return true; });
        }
        if (events.isEmpty()) card.addView(Ui.caption(requireContext(), "Nothing logged for this system yet."));
    }

    // ---------------------------------------------------------------- actions

    private void systemActions(HydroSystem s) {
        String[] items = {"Log reservoir work or a root check", "Log solution readings", "Reservoir log",
                s.active ? "Pause (not in use)" : "Resume", "Delete system"};
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(s.name)
                .setItems(items, (d, which) -> {
                    if (which == 0) showEvent(s);
                    else if (which == 1) main().push(EnvironmentFragment.of(s.locationId), getString(R.string.title_environment));
                    else if (which == 2) showLog(s);
                    else if (which == 3) repo.setHydroActive(s.id, !s.active, done(s.active ? "System paused." : "System resumed.", null, null, null));
                    else confirmDelete(s);
                })
                .show();
    }

    private void showLog(HydroSystem s) {
        List<ReservoirEvent> events = data.events.get(s.id);
        if (events == null || events.isEmpty()) {
            toast("Nothing logged for this system yet.");
            return;
        }
        String[] lines = new String[events.size()];
        for (int i = 0; i < lines.length; i++) {
            ReservoirEvent e = events.get(i);
            lines[i] = Formats.date(e.day) + " · " + e.kind.label() + (eventLine(e).isEmpty() ? "" : " · " + eventLine(e));
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Reservoir log · " + s.name)
                .setItems(lines, (d, which) -> confirmDelete(events.get(which)))
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void confirmDelete(HydroSystem s) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete " + s.name + " and its reservoir log? Readings logged at " + s.locationName + " stay.")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteHydroSystem(s.id, done("System deleted.", null, null, null)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(ReservoirEvent e) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete the entry \"" + e.kind.label() + "\" of " + Formats.date(e.day) + "?")
                .setPositiveButton(R.string.delete, (d, w) -> repo.deleteReservoirEvent(e.id, done("Entry deleted.", null, null, null)))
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

    private static double number(View form, int id) {
        return Formats.parse(((EditText) form.findViewById(id)).getText());
    }

    private static int whole(View form, int id) {
        double v = number(form, id);
        if (Double.isNaN(v)) return ((EditText) form.findViewById(id)).getText().toString().trim().isEmpty() ? 0 : -1;
        return v == Math.rint(v) && Math.abs(v) < 1e9 ? (int) v : -1;
    }

    private static String text(View form, int id) {
        CharSequence c = ((EditText) form.findViewById(id)).getText();
        String t = c == null ? "" : c.toString().trim();
        return t.isEmpty() ? null : t;
    }

    private void showAddSystem() {
        if (data == null) return;
        if (data.locations.isEmpty()) {
            toast("Add a location in Farm first: a system belongs to a location.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_hydro_system, null);
        List<String> places = new ArrayList<>();
        int[] place = {-1};
        for (int i = 0; i < data.locations.size(); i++) {
            Location l = data.locations.get(i);
            places.add(l.name + " · " + l.environment.getDisplayName());
            if (place[0] < 0 && l.environment.isSoilless()) place[0] = i;
        }
        AutoCompleteTextView placeView = form.findViewById(R.id.hs_location);
        placeView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, places));
        if (place[0] >= 0) placeView.setText(places.get(place[0]), false);
        placeView.setOnItemClickListener((p, v, pos, id) -> place[0] = pos);

        HydroSystem.Type[] types = HydroSystem.Type.values();
        List<String> typeLabels = new ArrayList<>();
        for (HydroSystem.Type t : types) typeLabels.add(t.label());
        AutoCompleteTextView typeView = form.findViewById(R.id.hs_type);
        typeView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, typeLabels));
        int[] type = {place[0] >= 0 && data.locations.get(place[0]).environment == EnvironmentType.AEROPONICS
                ? HydroSystem.Type.AEROPONIC.ordinal() : HydroSystem.Type.DWC.ordinal()};
        View mistRow = form.findViewById(R.id.hs_mist_row);
        Runnable refresh = () -> mistRow.setVisibility(types[type[0]].misting ? View.VISIBLE : View.GONE);
        typeView.setText(typeLabels.get(type[0]), false);
        typeView.setOnItemClickListener((p, v, pos, id) -> { type[0] = pos; refresh.run(); });
        refresh.run();

        AlertDialog d = dialog("Add system", form);
        Object[] map = {"location", R.id.hs_location_layout, "name", R.id.hs_name_layout, "Reservoir", R.id.hs_litres_layout,
                "sites", R.id.hs_sites_layout, "Misting", R.id.hs_row_err};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            HydroSystem s = new HydroSystem();
            s.locationId = place[0] >= 0 ? data.locations.get(place[0]).id : 0;
            s.name = text(form, R.id.hs_name);
            s.type = types[type[0]];
            s.reservoirLitres = number(form, R.id.hs_litres);
            s.sites = whole(form, R.id.hs_sites);
            s.mistOnSec = whole(form, R.id.hs_on);
            s.mistOffSec = whole(form, R.id.hs_off);
            s.notes = text(form, R.id.hs_notes);
            String err = HydroRules.validate(s);
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addHydroSystem(s, done("System saved.", d, form, map));
        });
    }

    private void showEvent(HydroSystem s) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_reservoir, null);
        ReservoirEvent.Kind[] kinds = ReservoirEvent.Kind.values();
        List<String> kindLabels = new ArrayList<>();
        for (ReservoirEvent.Kind k : kinds) kindLabels.add(k.label());
        AutoCompleteTextView kindView = form.findViewById(R.id.re_kind);
        kindView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, kindLabels));
        int[] kind = {0};
        kindView.setText(kindLabels.get(0), false);

        List<String> rootLabels = new ArrayList<>();
        for (int i = 1; i <= 5; i++) rootLabels.add(i + " · " + ReservoirEvent.ROOTS[i]);
        AutoCompleteTextView rootView = form.findViewById(R.id.re_roots);
        rootView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, rootLabels));
        int[] roots = {0};
        rootView.setOnItemClickListener((p, v, pos, id) -> roots[0] = pos + 1);
        TextView hint = form.findViewById(R.id.re_hint);
        EditText litresField = form.findViewById(R.id.re_litres);
        // The reservoir volume is filled in for a full change only; it is cleared again if another kind is chosen.
        String[] autoFilled = {null};
        Runnable refresh = () -> {
            ReservoirEvent.Kind k = kinds[kind[0]];
            boolean rootCheck = k == ReservoirEvent.Kind.ROOT_CHECK;
            form.findViewById(R.id.re_roots_layout).setVisibility(rootCheck ? View.VISIBLE : View.GONE);
            form.findViewById(R.id.re_litres_layout).setVisibility(rootCheck ? View.GONE : View.VISIBLE);
            form.findViewById(R.id.re_recipe_layout).setVisibility(rootCheck ? View.GONE : View.VISIBLE);
            if (k == ReservoirEvent.Kind.CHANGE && litresField.getText().length() == 0) {
                Ui.setNumber(litresField, s.reservoirLitres);
                autoFilled[0] = litresField.getText().toString();
            } else if (k != ReservoirEvent.Kind.CHANGE && autoFilled[0] != null
                    && autoFilled[0].equals(litresField.getText().toString())) {
                litresField.setText("");
                autoFilled[0] = null;
            }
            hint.setText(k == ReservoirEvent.Kind.CHANGE ? "Drain, then refill with fresh solution. Record the first fill as a full change too."
                    : k == ReservoirEvent.Kind.TOP_UP ? "Water or solution added to make up what the plants used."
                    : rootCheck ? "Healthy roots are white and firm; brown, slimy roots point to root rot."
                    : k == ReservoirEvent.Kind.ADJUST ? "Enter the pH and EC after adjusting; litres are optional."
                    : "Cleaning between crops or after root disease. Litres are optional.");
        };
        kindView.setOnItemClickListener((p, v, pos, id) -> { kind[0] = pos; refresh.run(); });
        refresh.run();
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.re_date_layout), form.findViewById(R.id.re_date), day);

        AlertDialog d = dialog(s.name, form);
        Object[] map = {"date", R.id.re_date_layout, "litres", R.id.re_litres_layout, "Litres", R.id.re_litres_layout,
                "full change", R.id.re_litres_layout, "pH", R.id.re_row_err, "EC", R.id.re_row_err, "roots", R.id.re_roots_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            ReservoirEvent e = new ReservoirEvent();
            e.systemId = s.id;
            e.day = day[0];
            e.kind = kinds[kind[0]];
            boolean rootCheck = e.kind == ReservoirEvent.Kind.ROOT_CHECK;
            e.litres = rootCheck ? Double.NaN : number(form, R.id.re_litres);
            e.recipe = rootCheck ? null : text(form, R.id.re_recipe);
            e.phAfter = number(form, R.id.re_ph);
            e.ecAfter = number(form, R.id.re_ec);
            e.roots = rootCheck ? roots[0] : 0;
            e.notes = text(form, R.id.re_notes);
            String err = HydroRules.validate(e, s, Formats.todayEpochDay());
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addReservoirEvent(e, done("Saved.", d, form, map));
        });
    }
}
