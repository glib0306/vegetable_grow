package com.vgi.feature.qr;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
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
import com.google.zxing.RGBLuminanceSource;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.export.QrLabels;
import com.vgi.core.ui.Ui;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.QrTarget;
import com.vgi.domain.usecases.QrCodes;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** FR-033 QR labels: show, share and print a label for a record, and scan a label to open its record. */
public class QrFragment extends Fragment {

    private View root;
    private VgiRepository repo;
    private List<QrTarget> all = new ArrayList<>();
    /** The chosen filter; null shows every kind. */
    private QrTarget.Kind filter = QrTarget.Kind.BATCH;
    private ActivityResultLauncher<String[]> pickImage;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pickImage = registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::scanImage);
        getParentFragmentManager().setFragmentResultListener(ScanFragment.RESULT, this,
                (key, b) -> handle(b.getString(ScanFragment.TEXT)));
        if (savedInstanceState != null) {
            String f = savedInstanceState.getString("filter");
            filter = f == null || f.isEmpty() ? null : QrTarget.Kind.valueOf(f);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("filter", filter == null ? "" : filter.name());
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_qr, container, false);
        repo = ServiceLocator.repository(requireContext());
        root.findViewById(R.id.qf_scan).setOnClickListener(v -> main().push(new ScanFragment(), "Scan a Label"));
        root.findViewById(R.id.qf_image).setOnClickListener(v -> pickImage.launch(new String[]{"image/*"}));
        root.findViewById(R.id.qf_print).setOnClickListener(v -> print());
        ((TextView) root.findViewById(R.id.qf_note)).setText("A label holds only a short reference such as VGI1:B:12, "
                + "never names or amounts. It opens its record on this phone, or on a phone restored from this phone's "
                + "backup; on another phone it is not recognised. Locations stand for fields, beds and containers. "
                + "Labels for single plants are not available: VGI records plants by batch. Scanning happens on the "
                + "phone and camera frames are not saved.");
        load();
        return root;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadQrTargets(new VgiRepository.Callback<List<QrTarget>>() {
            @Override public void onResult(List<QrTarget> value) {
                if (root == null) return;
                all = value;
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void bind() {
        ChipGroup chips = root.findViewById(R.id.qf_chips);
        chips.setOnCheckedChangeListener(null);
        chips.removeAllViews();
        addChip(chips, null, "All", all.size());
        for (QrTarget.Kind k : QrTarget.Kind.values()) addChip(chips, k, shortLabel(k), count(k));
        chips.setOnCheckedChangeListener((g, id) -> {
            Chip c = g.findViewById(id);
            if (c == null) return;
            filter = (QrTarget.Kind) c.getTag();
            bindList();
        });
        bindList();
    }

    private void addChip(ChipGroup chips, @Nullable QrTarget.Kind kind, String label, int n) {
        Chip c = Ui.chip(requireContext(), label + " " + n);
        c.setTag(kind);
        chips.addView(c);
        if (kind == filter) c.setChecked(true);
    }

    private void bindList() {
        LinearLayout list = root.findViewById(R.id.qf_list);
        list.removeAllViews();
        List<QrTarget> shown = shown();
        ((TextView) root.findViewById(R.id.qf_count)).setText(shown.isEmpty()
                ? "Nothing of this kind is recorded yet."
                : shown.size() + (shown.size() == 1 ? " record" : " records") + ". Tap one to see, share or open its label.");
        for (QrTarget t : shown) {
            View row = Ui.row(list, R.drawable.ic_qr, tile(t.kind), t.title, t.subtitle, "");
            row.setOnClickListener(v -> showLabel(t));
        }
    }

    private List<QrTarget> shown() {
        List<QrTarget> out = new ArrayList<>();
        for (QrTarget t : all) if (filter == null || t.kind == filter) out.add(t);
        return out;
    }

    private int count(QrTarget.Kind k) {
        int n = 0;
        for (QrTarget t : all) if (t.kind == k) n++;
        return n;
    }

    // ---------------------------------------------------------------- one label

    private void showLabel(QrTarget t) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_qr, null);
        String payload = QrCodes.payload(t.kind, t.id);
        ((ImageView) v.findViewById(R.id.qd_image)).setImageBitmap(QrLabels.bitmap(payload, 480));
        ((TextView) v.findViewById(R.id.qd_title)).setText(t.title);
        ((TextView) v.findViewById(R.id.qd_sub)).setText(t.kind.label + (t.subtitle == null ? "" : "\n" + t.subtitle));
        ((TextView) v.findViewById(R.id.qd_payload)).setText(payload);
        new MaterialAlertDialogBuilder(requireContext())
                .setView(v)
                .setPositiveButton("Open", (d, w) -> open(t))
                .setNeutralButton("Share", (d, w) -> shareImage(t))
                .setNegativeButton("Close", null)
                .show();
    }

    private void shareImage(QrTarget t) {
        Context app = requireContext().getApplicationContext();
        repo.run(() -> QrLabels.png(app, t), new VgiRepository.Callback<File>() {
            @Override public void onResult(File f) { send(f, "image/png", "VGI label: " + t.title); }
            @Override public void onError(Exception e) { toast("The image could not be made: " + e.getMessage()); }
        });
    }

    private void send(File f, String mime, String subject) {
        if (!isAdded()) return;
        Intent i = new Intent(Intent.ACTION_SEND)
                .setType(mime)
                .putExtra(Intent.EXTRA_STREAM, uri(f))
                .putExtra(Intent.EXTRA_SUBJECT, subject)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(i, "Share"));
        } catch (ActivityNotFoundException e) {
            toast("No app is available to share with.");
        }
    }

    private Uri uri(File f) {
        return FileProvider.getUriForFile(requireContext(), requireContext().getPackageName() + ".reports", f);
    }

    // ---------------------------------------------------------------- printing

    private void print() {
        List<QrTarget> shown = shown();
        if (shown.isEmpty()) {
            toast("Nothing to print in this list.");
            return;
        }
        String what = filter == null ? "All records" : shortLabel(filter);
        int pages = (shown.size() + 14) / 15;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Print labels")
                .setMessage("Make a PDF of " + shown.size() + (shown.size() == 1 ? " label" : " labels") + " (" + what
                        + "), 15 to an A4 page: " + pages + (pages == 1 ? " page" : " pages")
                        + ". Print it from a PDF viewer or share it to a print shop. The file is also kept under Reports.")
                .setPositiveButton("Make PDF", (d, w) -> {
                    Context app = requireContext().getApplicationContext();
                    repo.run(() -> QrLabels.sheet(app, shown, what), new VgiRepository.Callback<File>() {
                        @Override public void onResult(File f) { printed(f); }
                        @Override public void onError(Exception e) { toast("The labels could not be made: " + e.getMessage()); }
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void printed(File f) {
        if (!isAdded()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Labels saved")
                .setMessage(f.getName())
                .setPositiveButton("Open", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), "application/pdf")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try {
                        startActivity(i);
                    } catch (ActivityNotFoundException e) {
                        toast("No app on this device opens PDF files. Use Share instead.");
                    }
                })
                .setNeutralButton("Share", (d, w) -> send(f, "application/pdf", "VGI labels"))
                .setNegativeButton(R.string.ok, null)
                .show();
    }

    // ---------------------------------------------------------------- scanning

    private void scanImage(@Nullable Uri image) {
        if (image == null) return;
        Context app = requireContext().getApplicationContext();
        repo.run(() -> {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = app.getContentResolver().openInputStream(image)) {
                BitmapFactory.decodeStream(in, null, o);
            }
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / sample > 2000) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b;
            try (InputStream in = app.getContentResolver().openInputStream(image)) {
                b = BitmapFactory.decodeStream(in, null, o);
            }
            if (b == null) throw new VgiRepository.RuleException("The chosen file is not an image VGI can read.");
            int[] px = new int[b.getWidth() * b.getHeight()];
            b.getPixels(px, 0, b.getWidth(), 0, 0, b.getWidth(), b.getHeight());
            String text = QrCodes.decode(new RGBLuminanceSource(b.getWidth(), b.getHeight(), px));
            b.recycle();
            if (text == null) throw new VgiRepository.RuleException("No QR code was found in the image. "
                    + "Use a sharp, well-lit photo with the whole code in view.");
            return text;
        }, new VgiRepository.Callback<String>() {
            @Override public void onResult(String text) { handle(text); }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void handle(@Nullable String text) {
        if (text == null || !isAdded()) return;
        QrTarget code = QrCodes.parse(text);
        if (code == null) {
            if (QrCodes.looksLikeVgi(text)) {
                info("Label not recognised", "This looks like a VGI label, but this version of the app cannot read it:\n\n" + text);
            } else {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Not a VGI label")
                        .setMessage("The code says:\n\n" + (text.length() > 400 ? text.substring(0, 400) + "…" : text)
                                + "\n\nVGI does not open links or other codes.")
                        .setPositiveButton("Copy text", (d, w) -> {
                            ClipboardManager cm = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("QR code", text));
                            toast("Copied.");
                        })
                        .setNegativeButton(R.string.ok, null)
                        .show();
            }
            return;
        }
        repo.findQrTarget(code.kind, code.id, new VgiRepository.Callback<QrTarget>() {
            @Override public void onResult(QrTarget t) {
                if (!isAdded()) return;
                if (t == null) {
                    info("Record not on this phone", "This label is for " + code.kind.label.toLowerCase()
                            + " number " + code.id + ", which is not in this phone's records. It may have been deleted, "
                            + "or the label was printed on another phone.");
                } else {
                    toast("Scanned: " + t.title);
                    open(t);
                }
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    // ---------------------------------------------------------------- opening a record

    private void open(QrTarget t) {
        switch (t.kind) {
            case SPECIES:
                main().push(com.vgi.feature.vegetables.CropDetailFragment.of(t.id), t.title);
                break;
            case BATCH:
                main().push(com.vgi.feature.batch.BatchFragment.of(t.id), getString(R.string.title_batch));
                break;
            case HARVEST:
                main().push(com.vgi.feature.harvest.HarvestFragment.of(t.parentId), getString(R.string.title_harvest));
                break;
            case SYSTEM:
                main().push(new com.vgi.feature.hydro.HydroFragment(), getString(R.string.title_hydro));
                break;
            case SEED_LOT:
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(t.title)
                        .setMessage(t.subtitle + "\n\nSeed lots are kept in Nursery & Seeds, under Seed Inventory.")
                        .setPositiveButton("Open Nursery & Seeds", (d, w) ->
                                main().push(new com.vgi.feature.nursery.NurseryFragment(), getString(R.string.title_nursery)))
                        .setNegativeButton(R.string.cancel, null)
                        .show();
                break;
            case LOCATION:
                String[] screens = {"Environment readings", "Water & irrigation", "Pests & diseases", "Soil & fertilizer"};
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(t.title + " · " + t.subtitle)
                        .setItems(screens, (d, which) -> {
                            if (which == 0) main().push(com.vgi.feature.environment.EnvironmentFragment.of(t.id),
                                    getString(R.string.title_environment));
                            else if (which == 1) main().push(com.vgi.feature.water.WaterFragment.of(t.id),
                                    getString(R.string.title_water));
                            else if (which == 2) main().push(com.vgi.feature.pests.PestsFragment.of(t.id),
                                    getString(R.string.title_pests));
                            else main().push(com.vgi.feature.soil.SoilFragment.of(t.id), getString(R.string.title_soil));
                        })
                        .show();
                break;
        }
    }

    // ---------------------------------------------------------------- helpers

    private void info(String title, String message) {
        new MaterialAlertDialogBuilder(requireContext()).setTitle(title).setMessage(message)
                .setPositiveButton(R.string.ok, null).show();
    }

    private static String shortLabel(QrTarget.Kind k) {
        switch (k) {
            case SPECIES: return "Varieties";
            case LOCATION: return "Locations";
            case BATCH: return "Batches";
            case HARVEST: return "Harvests";
            case SEED_LOT: return "Seed lots";
            default: return "Equipment";
        }
    }

    private static int tile(QrTarget.Kind k) {
        switch (k) {
            case SPECIES: return R.drawable.bg_tile_green;
            case LOCATION: return R.drawable.bg_tile_teal;
            case BATCH: return R.drawable.bg_tile_blue;
            case HARVEST: return R.drawable.bg_tile_gold;
            case SEED_LOT: return R.drawable.bg_tile_purple;
            default: return R.drawable.bg_tile_red;
        }
    }

    private MainActivity main() { return (MainActivity) requireActivity(); }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
