package com.vgi.feature.nursery;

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
import com.vgi.domain.models.Location;
import com.vgi.domain.models.NurseryOverview;
import com.vgi.domain.models.SeedLot;
import com.vgi.domain.models.SeedlingCheck;
import com.vgi.domain.models.Sowing;
import com.vgi.domain.models.VegetableSpecies;
import com.vgi.domain.usecases.NurseryRules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** FR-016 nursery: seed inventory, sowings with germination and seedling checks, transplanting into a batch. */
public class NurseryFragment extends Fragment {

    /** Sowings due within this many days are listed under Due to Transplant. */
    private static final int DUE_SOON_DAYS = 3;

    private View root;
    private VgiRepository repo;
    private NurseryOverview data;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_nursery, container, false);
        repo = ServiceLocator.repository(requireContext());
        root.findViewById(R.id.nf_sow).setOnClickListener(v -> showSow(null));
        root.findViewById(R.id.nf_lot).setOnClickListener(v -> showLot());
        root.findViewById(R.id.nf_calc).setOnClickListener(v -> showCalculator(Double.NaN));
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadNursery(new VgiRepository.Callback<NurseryOverview>() {
            @Override public void onResult(NurseryOverview value) {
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

    private <T> VgiRepository.Callback<T> done(String message, @Nullable AlertDialog dialog, @Nullable View form, Object[] map) {
        return new VgiRepository.Callback<T>() {
            @Override public void onResult(T value) {
                if (dialog != null) dialog.dismiss();
                toast(message);
                load();
            }
            @Override public void onError(Exception e) {
                if (form != null) Ui.formError(form, e.getMessage(), map);
                else toast(e.getMessage());
            }
        };
    }

    private static String pct(double v) {
        return String.format(Locale.getDefault(), "%.0f %%", v);
    }

    private static String plural(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    private static String join(List<String> parts) {
        StringBuilder b = new StringBuilder();
        for (String p : parts) if (p != null && !p.isEmpty()) b.append(b.length() > 0 ? " · " : "").append(p);
        return b.toString();
    }

    private static View wrapRow(LinearLayout list, int icon, int bg, String title, String subtitle, String value) {
        View row = Ui.row(list, icon, bg, title, subtitle, value);
        ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(6);
        return row;
    }

    private MainActivity main() { return (MainActivity) requireActivity(); }

    // ---------------------------------------------------------------- binding

    private void bind() {
        long today = Formats.todayEpochDay();
        LinearLayout due = root.findViewById(R.id.nf_due), growing = root.findViewById(R.id.nf_growing),
                lots = root.findViewById(R.id.nf_lots), past = root.findViewById(R.id.nf_past);
        due.removeAllViews();
        growing.removeAllViews();
        lots.removeAllViews();
        past.removeAllViews();
        for (Sowing w : data.sowings) {
            if (w.status == Sowing.Status.GROWING) {
                long days = NurseryRules.daysToTransplant(w, today);
                if (days <= DUE_SOON_DAYS) {
                    String when = days < 0 ? "Overdue by " + plural((int) -days, "day", "days")
                            : days == 0 ? "Due today" : "Due in " + plural((int) days, "day", "days");
                    View row = wrapRow(due, R.drawable.ic_calendar, days < 0 ? R.drawable.bg_tile_red : R.drawable.bg_tile_gold,
                            w.speciesName + " · " + seedlingsLabel(w), when + " (" + Formats.date(w.plannedTransplantDay) + ")", "Move?");
                    row.setOnClickListener(v -> showTransplant(w));
                }
                View row = wrapRow(growing, R.drawable.ic_leaf, R.drawable.bg_tile_green,
                        w.speciesName + " · " + plural(w.seedsSown, "seed", "seeds"), growingSubtitle(w, today), germLabel(w));
                row.setOnClickListener(v -> sowingActions(w));
                row.setOnLongClickListener(v -> { confirmDelete(w); return true; });
            } else {
                String sub = w.status == Sowing.Status.TRANSPLANTED
                        ? plural(w.transplantedCount, "seedling", "seedlings") + " transplanted " + Formats.date(w.transplantedDay)
                        : "Ended in the nursery";
                View row = wrapRow(past, R.drawable.ic_leaf, w.status == Sowing.Status.TRANSPLANTED ? R.drawable.bg_tile_teal
                                : R.drawable.bg_tile_purple, w.speciesName + " · sown " + Formats.date(w.sownDay),
                        join(java.util.Arrays.asList(sub, w.seedLotLabel)), germLabel(w));
                row.setOnClickListener(v -> sowingActions(w));
                row.setOnLongClickListener(v -> { confirmDelete(w); return true; });
            }
        }
        if (due.getChildCount() == 0) due.addView(Ui.caption(requireContext(), "Nothing due in the next " + DUE_SOON_DAYS + " days."));
        if (growing.getChildCount() == 0) {
            growing.addView(Ui.caption(requireContext(), "No seeds in the nursery. Tap Sow Seeds to record a sowing; "
                    + "check it as seedlings come up and transplant it into a location when ready."));
        }
        if (past.getChildCount() == 0) past.addView(Ui.caption(requireContext(), "No transplanted or ended sowings yet."));
        for (SeedLot l : data.lots) {
            double measured = NurseryRules.lotGermination(l, data.sowings);
            List<String> parts = new ArrayList<>();
            parts.add("received " + Formats.date(l.receivedDay));
            if (!Double.isNaN(l.claimedGerminationPct)) parts.add("packet " + pct(l.claimedGerminationPct));
            if (!Double.isNaN(measured)) parts.add("came up " + pct(measured));
            if (l.useByDay != null) parts.add("use by " + Formats.date(l.useByDay));
            String remark = NurseryRules.lotRemark(l, measured, today);
            View row = wrapRow(lots, R.drawable.ic_box, remark != null ? R.drawable.bg_tile_gold : R.drawable.bg_tile_blue,
                    l.label(), join(parts) + (remark == null ? "" : "\n" + remark), plural(l.seedsLeft, "seed", "seeds"));
            row.setOnClickListener(v -> lotActions(l));
            row.setOnLongClickListener(v -> { confirmDelete(l); return true; });
        }
        if (data.lots.isEmpty()) {
            lots.addView(Ui.caption(requireContext(), "No seed lots yet. Add the packets you have to keep count of the seeds "
                    + "left and compare germination with the packet."));
        }
    }

    private static String seedlingsLabel(Sowing w) {
        return w.germinated >= 0 ? plural(w.germinated, "seedling", "seedlings") : plural(w.seedsSown, "seed", "seeds") + " sown";
    }

    private static String germLabel(Sowing w) {
        double g = NurseryRules.germinationPct(w);
        return Double.isNaN(g) ? "" : pct(g);
    }

    private String growingSubtitle(Sowing w, long today) {
        List<String> parts = new ArrayList<>();
        parts.add("Sown " + Formats.date(w.sownDay) + " (day " + (today - w.sownDay) + ")");
        if (w.seedLotLabel != null) parts.add(w.seedLotLabel);
        if (w.container != null) parts.add(w.container);
        StringBuilder b = new StringBuilder(join(parts));
        if (w.germinated < 0) b.append("\nNot checked yet");
        else {
            b.append("\n").append(plural(w.germinated, "seedling", "seedlings")).append(" up");
            int emergence = NurseryRules.daysToEmergence(w);
            if (emergence >= 0) b.append(", first seen on day ").append(emergence);
            if (w.quality > 0) b.append(" · quality ").append(SeedlingCheck.QUALITY[w.quality].toLowerCase(Locale.ROOT));
        }
        if (w.locationName != null) {
            b.append("\nKept at ").append(w.locationName);
            Map<EnvMetric, EnvReading> c = data.conditions.get(w.locationId);
            EnvReading t = c == null ? null : c.get(EnvMetric.AIR_TEMP), h = c == null ? null : c.get(EnvMetric.HUMIDITY);
            if (t != null || h != null) {
                b.append(": ");
                if (t != null) b.append(Formats.compact(t.value, 1)).append(" °C");
                if (t != null && h != null) b.append(", ");
                if (h != null) b.append(Formats.compact(h.value, 0)).append(" % humidity");
                EnvReading last = t != null ? t : h;
                b.append(" (logged ").append(Formats.date(last.day)).append(")");
            }
        }
        b.append("\nTransplant planned ").append(Formats.date(w.plannedTransplantDay));
        return b.toString();
    }

    // ---------------------------------------------------------------- actions

    private void sowingActions(Sowing w) {
        List<String> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (w.status == Sowing.Status.GROWING) {
            items.add("Record a check"); actions.add(() -> showCheck(w));
            items.add("Transplant…"); actions.add(() -> showTransplant(w));
        }
        items.add("Check history"); actions.add(() -> showHistory(w));
        if (w.batchId != null) {
            items.add("Open the planting batch");
            actions.add(() -> main().push(com.vgi.feature.batch.BatchFragment.of(w.batchId), getString(R.string.title_batch)));
        }
        if (w.status == Sowing.Status.GROWING) {
            items.add("End without transplanting"); actions.add(() -> confirmEnd(w));
        }
        items.add("Delete"); actions.add(() -> confirmDelete(w));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(w.speciesName + " · sown " + Formats.date(w.sownDay))
                .setItems(items.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .show();
    }

    private void confirmEnd(Sowing w) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("End this sowing without transplanting (for example, it failed or was given away)? Its records stay.")
                .setPositiveButton("End", (d, x) -> repo.endSowing(w.id, done("Sowing ended.", null, null, null)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(Sowing w) {
        String extra = w.batchId != null ? " The planting batch made from it stays." : "";
        extra += w.seedLotId != null ? " Its seeds go back to the seed lot's count." : "";
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete the " + w.speciesName + " sowing of " + Formats.date(w.sownDay) + " and its checks?" + extra)
                .setPositiveButton(R.string.delete, (d, x) -> repo.deleteSowing(w.id, done("Sowing deleted.", null, null, null)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void lotActions(SeedLot l) {
        StringBuilder b = new StringBuilder();
        b.append(plural(l.seedsLeft, "seed", "seeds")).append(" left of ").append(l.seedsReceived)
                .append("\nReceived ").append(Formats.date(l.receivedDay));
        if (l.supplier != null) b.append(" from ").append(l.supplier);
        if (l.useByDay != null) b.append("\nUse by ").append(Formats.date(l.useByDay));
        if (!Double.isNaN(l.claimedGerminationPct)) b.append("\nPacket germination ").append(pct(l.claimedGerminationPct));
        double measured = NurseryRules.lotGermination(l, data.sowings);
        if (!Double.isNaN(measured)) b.append("\nCame up in your sowings: ").append(pct(measured));
        if (l.notes != null) b.append("\n\n").append(l.notes);
        AlertDialog.Builder d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(l.label())
                .setMessage(b)
                .setNegativeButton(R.string.delete, (x, y) -> confirmDelete(l))
                .setNeutralButton("Seeds needed", (x, y) -> showCalculator(Double.isNaN(measured) ? l.claimedGerminationPct : measured));
        if (l.seedsLeft > 0) d.setPositiveButton("Sow", (x, y) -> showSow(l));
        else d.setPositiveButton(R.string.ok, null);
        d.show();
    }

    private void confirmDelete(SeedLot l) {
        boolean used = l.seedsLeft < l.seedsReceived;
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage("Delete " + l.label() + "?" + (used ? " Sowings from it keep their record." : ""))
                .setPositiveButton(R.string.delete, (d, x) -> repo.deleteSeedLot(l.id, done("Seed lot deleted.", null, null, null)))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showHistory(Sowing w) {
        repo.loadChecks(w.id, new VgiRepository.Callback<List<SeedlingCheck>>() {
            @Override public void onResult(List<SeedlingCheck> checks) {
                if (root == null) return;
                if (checks.isEmpty()) {
                    toast("No checks recorded for this sowing yet.");
                    return;
                }
                String[] lines = new String[checks.size()];
                for (int i = 0; i < lines.length; i++) {
                    SeedlingCheck k = checks.get(i);
                    List<String> parts = new ArrayList<>();
                    parts.add(Formats.date(k.day) + " (day " + (k.day - w.sownDay) + ")");
                    parts.add(k.germinated + " up (" + pct(100.0 * k.germinated / w.seedsSown) + ")");
                    if (k.trueLeaves >= 0) parts.add(plural(k.trueLeaves, "true leaf", "true leaves"));
                    if (!Double.isNaN(k.heightCm)) parts.add(Formats.compact(k.heightCm, 1) + " cm");
                    if (k.quality > 0) parts.add(SeedlingCheck.QUALITY[k.quality]);
                    if (k.notes != null) parts.add(k.notes);
                    lines[i] = join(parts);
                }
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Checks · " + w.speciesName)
                        .setItems(lines, (d, which) -> new MaterialAlertDialogBuilder(requireContext())
                                .setMessage("Delete the check of " + Formats.date(checks.get(which).day) + "?")
                                .setPositiveButton(R.string.delete, (x, y) -> repo.deleteCheck(checks.get(which).id,
                                        done("Check deleted.", null, null, null)))
                                .setNegativeButton(R.string.cancel, null)
                                .show())
                        .setPositiveButton(R.string.ok, null)
                        .show();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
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

    /** A whole number from a field, -1 when empty and -2 when not a whole number. */
    private static int whole(View form, int id) {
        double v = number(form, id);
        if (Double.isNaN(v)) return ((EditText) form.findViewById(id)).getText().toString().trim().isEmpty() ? -1 : -2;
        return v == Math.rint(v) && v < Integer.MAX_VALUE ? (int) v : -2;
    }

    private static String text(View form, int id) {
        CharSequence s = ((EditText) form.findViewById(id)).getText();
        String t = s == null ? "" : s.toString().trim();
        return t.isEmpty() ? null : t;
    }

    private int[] cropDropdown(AutoCompleteTextView view, long preset, Runnable onChange) {
        List<String> names = new ArrayList<>();
        int[] chosen = {-1};
        for (int i = 0; i < data.species.size(); i++) {
            names.add(data.species.get(i).commonName);
            if (data.species.get(i).id == preset) chosen[0] = i;
        }
        view.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, names));
        if (chosen[0] >= 0) view.setText(names.get(chosen[0]), false);
        view.setOnItemClickListener((p, v, pos, id) -> { chosen[0] = pos; if (onChange != null) onChange.run(); });
        return chosen;
    }

    private void showSow(@Nullable SeedLot preset) {
        if (data == null) return;
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_sowing, null);
        AutoCompleteTextView lotView = form.findViewById(R.id.sw_lot);
        TextView hint = form.findViewById(R.id.sw_hint);
        EditText seeds = form.findViewById(R.id.sw_seeds);
        List<SeedLot> lotChoices = new ArrayList<>();
        SeedLot[] lot = {preset};
        int[][] crop = new int[1][];
        Runnable refreshHint = () -> {
            SeedLot l = lot[0];
            double rate = l == null ? Double.NaN : NurseryRules.lotGermination(l, data.sowings);
            if (l != null && Double.isNaN(rate)) rate = l.claimedGerminationPct;
            StringBuilder b = new StringBuilder();
            if (l != null) b.append(plural(l.seedsLeft, "seed", "seeds")).append(" left in this lot. ");
            int n = whole(form, R.id.sw_seeds);
            if (!Double.isNaN(rate) && n > 0) {
                b.append("At ").append(pct(rate)).append(" germination, expect about ")
                        .append(Math.round(n * rate / 100)).append(" seedlings.");
            }
            hint.setText(b.toString().trim());
            hint.setVisibility(b.length() == 0 ? View.GONE : View.VISIBLE);
        };
        Runnable refreshLots = () -> {
            lotChoices.clear();
            List<String> labels = new ArrayList<>();
            labels.add("Seed not in the inventory");
            long speciesId = crop[0][0] >= 0 ? data.species.get(crop[0][0]).id : -1;
            for (SeedLot l : data.lots) {
                if (l.speciesId == speciesId && l.seedsLeft > 0) {
                    lotChoices.add(l);
                    labels.add(l.label() + " · " + l.seedsLeft + " left");
                }
            }
            lotView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
            int index = lot[0] == null ? -1 : lotChoices.indexOf(lot[0]);
            if (index < 0) lot[0] = null;
            lotView.setText(labels.get(index + 1), false);
            refreshHint.run();
        };
        lotView.setOnItemClickListener((p, v, pos, id) -> {
            lot[0] = pos == 0 ? null : lotChoices.get(pos - 1);
            refreshHint.run();
        });
        crop[0] = cropDropdown(form.findViewById(R.id.sw_crop), preset == null ? -1 : preset.speciesId, refreshLots);
        refreshLots.run();
        Ui.onChange(refreshHint, seeds);
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.sw_date_layout), form.findViewById(R.id.sw_date), day);
        ((EditText) form.findViewById(R.id.sw_weeks)).setText(String.valueOf(NurseryRules.DEFAULT_TRANSPLANT_DAYS / 7));

        List<String> places = new ArrayList<>();
        places.add("Not set");
        for (Location l : data.locations) places.add(l.name + " · " + l.environment.getDisplayName());
        AutoCompleteTextView placeView = form.findViewById(R.id.sw_location);
        placeView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, places));
        placeView.setText(places.get(0), false);
        int[] place = {0};
        placeView.setOnItemClickListener((p, v, pos, id) -> place[0] = pos);

        AlertDialog d = dialog("Sow seeds", form);
        Object[] map = {"before this seed lot", R.id.sw_date_layout, "seed lot", R.id.sw_lot_layout, "crop", R.id.sw_crop_layout, "left in this lot", R.id.sw_seeds_layout,
                "seeds sown", R.id.sw_seeds_layout, "Seeds sown", R.id.sw_seeds_layout, "sowing date", R.id.sw_date_layout,
                "transplant", R.id.sw_weeks_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Sowing w = new Sowing();
            w.speciesId = crop[0][0] >= 0 ? data.species.get(crop[0][0]).id : 0;
            w.seedLotId = lot[0] == null ? null : lot[0].id;
            w.seedsSown = Math.max(0, whole(form, R.id.sw_seeds));
            w.sownDay = day[0];
            int weeks = whole(form, R.id.sw_weeks);
            w.plannedTransplantDay = weeks > 0 ? w.sownDay + weeks * 7L : w.sownDay;
            w.locationId = place[0] == 0 ? null : data.locations.get(place[0] - 1).id;
            w.container = text(form, R.id.sw_container);
            w.notes = text(form, R.id.sw_notes);
            String err = NurseryRules.validate(w, lot[0], Formats.todayEpochDay());
            if (err != null && err.startsWith("The transplant date")) {
                err = "Enter the weeks until transplanting: 1 to " + NurseryRules.MAX_NURSERY_DAYS / 7 + ".";
            }
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addSowing(w, done("Sowing saved.", d, form, map));
        });
    }

    private void showLot() {
        if (data == null) return;
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_seed_lot, null);
        int[] crop = cropDropdown(form.findViewById(R.id.sl_crop), -1, null);
        long[] received = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.sl_received_layout), form.findViewById(R.id.sl_received), received);
        long[] useBy = {Formats.todayEpochDay() + 365};
        boolean[] useBySet = {false};
        EditText useByField = form.findViewById(R.id.sl_useby);
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.sl_useby_layout), useByField, useBy, true);
        useByField.setText("");
        Ui.onChange(() -> useBySet[0] = useByField.getText().length() > 0, useByField);

        AlertDialog d = dialog("Add seed lot", form);
        Object[] map = {"crop", R.id.sl_crop_layout, "seeds", R.id.sl_seeds_layout, "Seeds", R.id.sl_seeds_layout,
                "germination", R.id.sl_germ_layout, "received", R.id.sl_received_layout, "use-by", R.id.sl_useby_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            SeedLot l = new SeedLot();
            l.speciesId = crop[0] >= 0 ? data.species.get(crop[0]).id : 0;
            l.variety = text(form, R.id.sl_variety);
            l.seedsReceived = Math.max(0, whole(form, R.id.sl_seeds));
            l.claimedGerminationPct = number(form, R.id.sl_germ);
            l.receivedDay = received[0];
            l.useByDay = useBySet[0] ? useBy[0] : null;
            l.supplier = text(form, R.id.sl_supplier);
            l.lotCode = text(form, R.id.sl_code);
            l.notes = text(form, R.id.sl_notes);
            String err = NurseryRules.validate(l, Formats.todayEpochDay());
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addSeedLot(l, done("Seed lot saved.", d, form, map));
        });
    }

    private void showCheck(Sowing w) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_seedling_check, null);
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.sc_date_layout), form.findViewById(R.id.sc_date), day);
        EditText up = form.findViewById(R.id.sc_up);
        if (w.germinated >= 0) up.setText(String.valueOf(w.germinated));
        TextView hint = form.findViewById(R.id.sc_hint);
        Runnable refresh = () -> {
            int n = whole(form, R.id.sc_up);
            hint.setText(n >= 0 && n <= w.seedsSown ? "Germination: " + pct(100.0 * n / w.seedsSown) + " of " + w.seedsSown + " seeds sown."
                    : "Count every seedling up, including weak ones, out of " + w.seedsSown + " seeds sown.");
        };
        Ui.onChange(refresh, up);
        refresh.run();
        List<String> qualities = new ArrayList<>();
        qualities.add("Not scored");
        for (int i = 1; i <= 5; i++) qualities.add(i + " · " + SeedlingCheck.QUALITY[i]);
        AutoCompleteTextView q = form.findViewById(R.id.sc_quality);
        q.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, qualities));
        q.setText(qualities.get(0), false);
        int[] quality = {0};
        TextView qHint = form.findViewById(R.id.sc_quality_hint);
        qHint.setText("Score how sturdy and even the seedlings are, from 1 (poor) to 5 (excellent).");
        q.setOnItemClickListener((p, v, pos, id) -> {
            quality[0] = pos;
            qHint.setText(pos == 0 ? "Score how sturdy and even the seedlings are, from 1 (poor) to 5 (excellent)."
                    : SeedlingCheck.QUALITY_HINT[pos]);
        });

        AlertDialog d = dialog("Seedling check · " + w.speciesName, form);
        Object[] map = {"date", R.id.sc_date_layout, "seedlings up", R.id.sc_up_layout, "Seedlings up", R.id.sc_up_layout,
                "True leaves", R.id.sc_row_err, "Height", R.id.sc_row_err, "quality", R.id.sc_quality_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            SeedlingCheck k = new SeedlingCheck();
            k.sowingId = w.id;
            k.day = day[0];
            k.germinated = whole(form, R.id.sc_up);
            int leaves = whole(form, R.id.sc_leaves);
            k.trueLeaves = leaves == -1 ? -1 : leaves;
            k.heightCm = number(form, R.id.sc_height);
            k.quality = quality[0];
            k.notes = text(form, R.id.sc_notes);
            String err = k.germinated == -2 ? "Enter the seedlings up as a whole number."
                    : leaves == -2 || leaves < -1 ? "True leaves must be a whole number from 0 to 20."
                    : NurseryRules.validate(k, w, Formats.todayEpochDay());
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.addCheck(k, done("Check saved.", d, form, map));
        });
    }

    private void showTransplant(Sowing w) {
        if (data.locations.isEmpty()) {
            toast("Add a location in Farm first: seedlings are transplanted into a location.");
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_transplant, null);
        ((TextView) form.findViewById(R.id.tp_info)).setText(w.speciesName + ", sown " + Formats.date(w.sownDay) + ": "
                + (w.germinated >= 0 ? plural(w.germinated, "seedling", "seedlings") + " at the last check."
                : "not checked yet; " + plural(w.seedsSown, "seed", "seeds") + " sown."));
        List<String> places = new ArrayList<>();
        for (Location l : data.locations) places.add(l.name + " · " + l.environment.getDisplayName());
        AutoCompleteTextView placeView = form.findViewById(R.id.tp_location);
        placeView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, places));
        int[] place = {-1};
        placeView.setOnItemClickListener((p, v, pos, id) -> place[0] = pos);
        ((EditText) form.findViewById(R.id.tp_count)).setText(String.valueOf(w.germinated > 0 ? w.germinated : w.seedsSown));
        long[] day = {Formats.todayEpochDay()};
        Ui.dateField(getChildFragmentManager(), form.findViewById(R.id.tp_date_layout), form.findViewById(R.id.tp_date), day);

        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Transplant")
                .setView(form)
                .setPositiveButton("Transplant", null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        Object[] map = {"where", R.id.tp_location_layout, "seedlings", R.id.tp_count_layout, "Seedlings", R.id.tp_count_layout,
                "date", R.id.tp_date_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            int count = whole(form, R.id.tp_count);
            String err = place[0] < 0 ? "Choose where the seedlings go."
                    : NurseryRules.validateTransplant(w, count, day[0], Formats.todayEpochDay());
            Ui.formError(form, err, map);
            if (err != null) return;
            Location target = data.locations.get(place[0]);
            repo.transplant(w.id, target.id, count, day[0], new VgiRepository.Callback<Long>() {
                @Override public void onResult(Long batchId) {
                    d.dismiss();
                    load();
                    if (getView() != null) {
                        Snackbar.make(getView(), plural(count, "seedling", "seedlings") + " moved to " + target.name + ".",
                                Snackbar.LENGTH_LONG)
                                .setAction("Open batch", x -> main().push(com.vgi.feature.batch.BatchFragment.of(batchId),
                                        getString(R.string.title_batch)))
                                .show();
                    }
                }
                @Override public void onError(Exception e) { Ui.formError(form, e.getMessage(), map); }
            });
        });
    }

    private void showCalculator(double germination) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_seed_calc, null);
        EditText plants = form.findViewById(R.id.sk_plants), germ = form.findViewById(R.id.sk_germ);
        TextView result = form.findViewById(R.id.sk_result);
        if (!Double.isNaN(germination)) Ui.setNumber(germ, Math.round(germination));
        Runnable refresh = () -> {
            int n = whole(form, R.id.sk_plants);
            double g = Formats.parse(germ.getText());
            int seeds = n > 0 && g > 0 && g <= 100 ? NurseryRules.seedsFor(n, g) : -1;
            result.setText(seeds > 0
                    ? "Sow about " + plural(seeds, "seed", "seeds") + ": " + n + " plants at " + pct(g) + " germination, plus "
                    + Math.round(NurseryRules.SPARE * 100) + " % spare for weak seedlings."
                    : "Enter the plants you want and the germination rate (from the packet or your own sowings) from 1 to 100 %.");
        };
        Ui.onChange(refresh, plants, germ);
        refresh.run();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Seeds needed")
                .setView(form)
                .setPositiveButton(R.string.ok, null)
                .show();
    }
}
