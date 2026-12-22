package com.vgi.feature.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.BuildConfig;
import com.vgi.MainActivity;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.database.BackupManager;
import com.vgi.core.database.VgiDatabaseHelper;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;

import java.io.File;
import java.util.List;

/** FR-034 backup and recovery, FR-036 settings (units, theme). */
public class SettingsFragment extends Fragment {

    private View root;
    private BackupManager backups;
    private VgiRepository repo;

    @Nullable
    private androidx.activity.result.ActivityResultLauncher<String> saveCopy;
    private androidx.activity.result.ActivityResultLauncher<String[]> openBackup;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The user picks the place (SD card, USB drive, Downloads); no storage permission is needed.
        saveCopy = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.CreateDocument(), this::copyTo);
        openBackup = registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(), this::importFrom);
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_settings, container, false);
        backups = ServiceLocator.backups(requireContext());
        repo = ServiceLocator.repository(requireContext());

        RadioGroup units = root.findViewById(R.id.units_group);
        units.check(Formats.imperial(requireContext()) ? R.id.units_imperial : R.id.units_metric);
        units.setOnCheckedChangeListener((g, id) -> Formats.prefs(requireContext()).edit()
                .putString("units", id == R.id.units_imperial ? "IMPERIAL" : "METRIC").apply());
        currencyChoice((ViewGroup) units.getParent());

        RadioGroup theme = root.findViewById(R.id.theme_group);
        String current = Formats.prefs(requireContext()).getString("theme", "DARK");
        theme.check("LIGHT".equals(current) ? R.id.theme_light : "DARK".equals(current) ? R.id.theme_dark : R.id.theme_system);
        theme.setOnCheckedChangeListener((g, id) -> {
            String value = id == R.id.theme_light ? "LIGHT" : id == R.id.theme_dark ? "DARK" : "SYSTEM";
            Formats.prefs(requireContext()).edit().putString("theme", value).apply();
            MainActivity.applyTheme(value);
        });

        ((TextView) root.findViewById(R.id.backup_location))
                .setText(getString(R.string.backup_location, backups.backupDir().getAbsolutePath()));
        ((TextView) root.findViewById(R.id.about_version)).setText("Version"
                + " " + BuildConfig.VERSION_NAME + " · database v" + VgiDatabaseHelper.DB_VERSION);

        root.findViewById(R.id.users_card).setOnClickListener(v ->
                ((MainActivity) requireActivity()).push(new com.vgi.feature.users.UsersFragment(), "Users & Access"));

        root.findViewById(R.id.backup_now).setOnClickListener(v -> {
            if (dataAllowed())
                // Run on the repository thread so no query is open while the database is closed.
                repo.run(backups::createBackup, new VgiRepository.Callback<File>() {
                    @Override public void onResult(File f) { toast(getString(R.string.backup_done, f.getName())); }
                    @Override public void onError(Exception e) { toast(e.getMessage()); }
                });
        });
        root.findViewById(R.id.restore).setOnClickListener(v -> { if (dataAllowed()) chooseRestore(); });
        root.findViewById(R.id.backup_copy).setOnClickListener(v -> { if (dataAllowed()) chooseCopy(); });

        RadioGroup auto = root.findViewById(R.id.auto_group);
        String mode = com.vgi.core.database.BackupScheduler.mode(requireContext());
        auto.check(com.vgi.core.database.BackupScheduler.DAILY.equals(mode) ? R.id.auto_daily
                : com.vgi.core.database.BackupScheduler.WEEKLY.equals(mode) ? R.id.auto_weekly : R.id.auto_off);
        auto.setOnCheckedChangeListener((g, id) -> {
            com.vgi.core.database.BackupScheduler.set(requireContext(), id == R.id.auto_daily
                    ? com.vgi.core.database.BackupScheduler.DAILY : id == R.id.auto_weekly
                    ? com.vgi.core.database.BackupScheduler.WEEKLY : com.vgi.core.database.BackupScheduler.OFF);
            bindAutoInfo();
        });
        bindAutoInfo();
        return root;
    }

    /** FR-035: who is using the app decides whether backups can be made, copied or restored. */
    private com.vgi.domain.models.UserAccount user;

    @Override
    public void onResume() {
        super.onResume();
        repo.currentUser(new VgiRepository.Callback<com.vgi.domain.models.UserAccount>() {
            @Override public void onResult(com.vgi.domain.models.UserAccount u) {
                if (root == null) return;
                user = u;
                boolean lock = com.vgi.core.Session.lockOn(requireContext());
                ((TextView) root.findViewById(R.id.users_info)).setText("Using the app as " + u.name + " · "
                        + u.role.label + ". App lock " + (lock ? "on" : "off") + ". Tap to manage users, PINs and the lock.");
                RadioGroup auto = root.findViewById(R.id.auto_group);
                for (int i = 0; i < auto.getChildCount(); i++) auto.getChildAt(i).setEnabled(u.role.canManageData());
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private boolean dataAllowed() {
        if (user != null && user.role.canManageData()) return true;
        toast(user == null ? "Still loading; try again." : "Backups and restores need an Administrator or Farm owner. "
                + "You are using the app as " + user.name + " (" + user.role.label + ").");
        return false;
    }

    private void bindAutoInfo() {
        File last = backups.lastAutomatic();
        String mode = com.vgi.core.database.BackupScheduler.mode(requireContext());
        StringBuilder b = new StringBuilder();
        if (com.vgi.core.database.BackupScheduler.OFF.equals(mode)) b.append("Off. ");
        else b.append("Android runs it about once a ").append(com.vgi.core.database.BackupScheduler.DAILY.equals(mode) ? "day" : "week")
                .append(" when the battery is not low; the exact time varies. ");
        b.append("The newest ").append(BackupManager.AUTO_KEEP).append(" automatic backups are kept; backups you make yourself are never deleted. ");
        b.append(last == null ? "No automatic backup yet." : "Last automatic backup: " + last.getName() + ".");
        b.append(" Backups stay on this phone: use Save Copy to put one on an SD card, a USB drive or a computer.");
        ((TextView) root.findViewById(R.id.auto_info)).setText(b);
    }

    private File pendingCopy;

    private void chooseCopy() {
        List<File> files = backups.listBackups();
        if (files.isEmpty()) {
            toast(getString(R.string.no_backups));
            return;
        }
        String[] names = new String[files.size()];
        for (int i = 0; i < names.length; i++) names[i] = files.get(i).getName();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Save a copy of")
                .setItems(names, (d, which) -> askPassword(files.get(which)))
                .show();
    }

    private char[] pendingPassword;

    /** FR-034: a copy leaving the phone can be locked with a password (AES-256-GCM). */
    private void askPassword(File backup) {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = com.vgi.core.ui.Ui.dp(requireContext(), 24);
        form.setPadding(pad, pad / 3, pad, 0);
        TextView info = com.vgi.core.ui.Ui.caption(requireContext(), "The copy holds the database and the growth photos. "
                + "A password keeps it private if the card or drive is lost. Without the password it cannot be "
                + "restored, and it cannot be recovered. Leave both fields empty for no password.");
        form.addView(info);
        EditText pw = passwordField(form, "Password (optional)");
        EditText pw2 = passwordField(form, "Repeat the password");
        TextView error = com.vgi.core.ui.Ui.caption(requireContext(), "");
        error.setTextColor(com.google.android.material.color.MaterialColors.getColor(error, com.google.android.material.R.attr.colorError));
        error.setVisibility(View.GONE);
        form.addView(error);
        androidx.appcompat.app.AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Save a copy of " + backup.getName())
                .setView(form)
                .setPositiveButton("Continue", null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        d.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = pw.getText() == null ? "" : pw.getText().toString();
            String b = pw2.getText() == null ? "" : pw2.getText().toString();
            String err = a.isEmpty() && b.isEmpty() ? null : com.vgi.core.database.BackupArchive.validatePassword(a, b);
            error.setText(err == null ? "" : err);
            error.setVisibility(err == null ? View.GONE : View.VISIBLE);
            if (err != null) return;
            d.dismiss();
            pendingCopy = backup;
            pendingPassword = a.isEmpty() ? null : a.toCharArray();
            String name = backup.getName().replaceFirst("\\.db$", "") + (pendingPassword == null ? "" : "-locked") + ".vgi";
            saveCopy.launch(name);
        });
    }

    private EditText passwordField(LinearLayout form, String hint) {
        com.google.android.material.textfield.TextInputLayout layout = new com.google.android.material.textfield.TextInputLayout(
                requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint);
        layout.setEndIconMode(com.google.android.material.textfield.TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        com.google.android.material.textfield.TextInputEditText e =
                new com.google.android.material.textfield.TextInputEditText(layout.getContext());
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(e);
        form.addView(layout);
        return e;
    }

    private void copyTo(@Nullable android.net.Uri target) {
        File src = pendingCopy;
        char[] password = pendingPassword;
        pendingCopy = null;
        pendingPassword = null;
        if (target == null || src == null) return;
        android.content.ContentResolver resolver = requireContext().getContentResolver();
        repo.run(() -> {
            try (java.io.OutputStream out = resolver.openOutputStream(target)) {
                if (out == null) throw new java.io.IOException("The chosen location cannot be written.");
                backups.export(src, out, password);
            } finally {
                if (password != null) java.util.Arrays.fill(password, '\0');
            }
            return true;
        }, new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean ok) { toast(password != null ? "Locked copy saved." : "Copy saved."); }
            @Override public void onError(Exception e) { toast("Could not save the copy: " + e.getMessage()); }
        });
    }

    private void importFrom(@Nullable android.net.Uri source) {
        importFrom(source, null);
    }

    /** Reads a plain database, a ".vgi" copy, or a locked copy (then asks for its password). */
    private void importFrom(@Nullable android.net.Uri source, @Nullable char[] password) {
        if (source == null) return;
        android.content.ContentResolver resolver = requireContext().getContentResolver();
        repo.run(() -> {
            try (java.io.InputStream in = resolver.openInputStream(source)) {
                if (in == null) throw new java.io.IOException("The chosen file cannot be read.");
                return backups.importBackup(in, password);
            } finally {
                if (password != null) java.util.Arrays.fill(password, '\0');
            }
        }, new VgiRepository.Callback<File>() {
            @Override public void onResult(File f) { confirmRestore(f); }
            @Override public void onError(Exception e) {
                if (e instanceof com.vgi.core.database.BackupArchive.WrongPasswordException && isAdded()) askImportPassword(source, e.getMessage());
                else toast(e.getMessage());
            }
        });
    }

    private void askImportPassword(android.net.Uri source, String message) {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = com.vgi.core.ui.Ui.dp(requireContext(), 24);
        form.setPadding(pad, pad / 3, pad, 0);
        form.addView(com.vgi.core.ui.Ui.caption(requireContext(), message));
        EditText pw = passwordField(form, "Password");
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Locked copy")
                .setView(form)
                .setPositiveButton("Open", (d, w) -> {
                    String a = pw.getText() == null ? "" : pw.getText().toString();
                    importFrom(source, a.toCharArray());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void chooseRestore() {
        List<File> files = backups.listBackups();
        String[] names = new String[files.size() + 1];
        for (int i = 0; i < files.size(); i++) names[i] = files.get(i).getName();
        names[files.size()] = "From a file elsewhere (SD card, USB, Downloads)…";
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.restore)
                .setItems(names, (d, which) -> {
                    if (which == files.size()) openBackup.launch(new String[]{"*/*"});
                    else confirmRestore(files.get(which));
                })
                .show();
    }

    private void confirmRestore(File file) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(getString(R.string.restore_confirm, file.getName()))
                .setPositiveButton(R.string.restore, (d, w) -> repo.run(() -> {
                    backups.restore(file);
                    return file;
                }, new VgiRepository.Callback<File>() {
                    @Override public void onResult(File f) { toast(getString(R.string.restore_done, f.getName())); }
                    @Override public void onError(Exception e) { toast(e.getMessage()); }
                }))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void toast(String message) {
        if (root != null) Snackbar.make(root, message == null ? "Error" : message, Snackbar.LENGTH_LONG).show();
    }

    /** Common ISO 4217 codes, kept short so the list stays easy to scan. */
    private static final String[] CURRENCIES = {"USD", "EUR", "GBP", "JPY", "KRW", "CNY", "INR", "AUD", "CAD", "NZD",
            "CHF", "SEK", "NOK", "DKK", "PLN", "BRL", "MXN", "ARS", "CLP", "COP", "PEN", "ZAR", "NGN", "KES", "GHS",
            "EGP", "MAD", "TRY", "SAR", "AED", "ILS", "PKR", "BDT", "LKR", "NPR", "IDR", "MYR", "SGD", "THB", "VND",
            "PHP", "HKD", "TWD", "UAH", "RUB"};

    /** FR-036 currency: only changes how amounts are shown; stored amounts are never converted. */
    private void currencyChoice(ViewGroup card) {
        java.util.List<String> labels = new java.util.ArrayList<>();
        labels.add("None (plain numbers)");
        for (String code : CURRENCIES) {
            String name;
            try {
                name = java.util.Currency.getInstance(code).getDisplayName();
            } catch (IllegalArgumentException e) {
                continue;
            }
            labels.add(code + " · " + name);
        }
        com.google.android.material.textfield.TextInputLayout l = (com.google.android.material.textfield.TextInputLayout)
                LayoutInflater.from(requireContext()).inflate(R.layout.item_dropdown, card, false);
        l.setHint("Currency");
        android.widget.AutoCompleteTextView pick = l.findViewById(R.id.dd_text);
        pick.setAdapter(new android.widget.ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, labels));
        String current = Formats.currency(requireContext());
        String shown = labels.get(0);
        for (String x : labels) if (!current.isEmpty() && x.startsWith(current + " ")) shown = x;
        pick.setText(shown, false);
        pick.setOnItemClickListener((p, v, pos, id) -> Formats.prefs(requireContext()).edit()
                .putString("currency", pos == 0 ? "" : labels.get(pos).substring(0, 3)).apply());
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) l.getLayoutParams();
        lp.topMargin = com.vgi.core.ui.Ui.dp(requireContext(), 10);
        card.addView(l, lp);
        android.widget.TextView note = com.vgi.core.ui.Ui.caption(requireContext(),
                "Changes only how amounts are shown. Amounts already entered are not converted.");
        card.addView(note);
    }
}
