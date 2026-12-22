package com.vgi.feature.users;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.Session;
import com.vgi.core.ui.Ui;
import com.vgi.core.utilities.Formats;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.AccessOverview;
import com.vgi.domain.models.Role;
import com.vgi.domain.models.UserAccount;
import com.vgi.domain.usecases.AccessRules;

import java.util.ArrayList;
import java.util.List;

/** FR-035 local users, roles, PINs and the app lock. */
public class UsersFragment extends Fragment {

    private View root;
    private VgiRepository repo;
    private AccessOverview data;
    private boolean binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_users, container, false);
        repo = ServiceLocator.repository(requireContext());

        root.findViewById(R.id.uf_add).setOnClickListener(v -> {
            if (admin()) showUserDialog(null);
        });
        root.findViewById(R.id.uf_pin).setOnClickListener(v -> {
            if (data != null) showPinDialog(data.current);
        });
        root.findViewById(R.id.uf_lock_now).setOnClickListener(v -> {
            if (!Session.lockOn(requireContext())) {
                toast("Turn on the app lock first.");
                return;
            }
            Session.lockNow();
            startActivity(new Intent(requireContext(), LockActivity.class));
        });
        ((SwitchMaterial) root.findViewById(R.id.uf_lock)).setOnCheckedChangeListener(this::onLockChanged);

        LinearLayout roles = root.findViewById(R.id.uf_roles);
        for (Role r : Role.values()) {
            View row = Ui.row(roles, R.drawable.ic_person, tile(r), r.label, r.rights, "");
            ((TextView) row.findViewById(R.id.row_subtitle)).setMaxLines(4);
        }
        ((TextView) root.findViewById(R.id.uf_note)).setText("Roles decide what can be changed on this phone. "
                + "The activity log above shows who saved each change; there are no permissions per location. "
                + "Users exist only on this phone; there is no online account.");
        load();
        return root;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (data != null) load();   // Back from the lock screen, possibly as another user.
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        root = null;
    }

    private void load() {
        repo.loadAccess(new VgiRepository.Callback<AccessOverview>() {
            @Override public void onResult(AccessOverview value) {
                if (root == null) return;
                data = value;
                bind();
            }
            @Override public void onError(Exception e) { toast(e.getMessage()); }
        });
    }

    private void bind() {
        LinearLayout current = root.findViewById(R.id.uf_current);
        current.removeAllViews();
        UserAccount me = data.current;
        Ui.row(current, R.drawable.ic_person, tile(me.role), me.name, me.role.label + " · " + me.role.rights,
                me.hasPin ? "PIN set" : "No PIN");
        ((TextView) current.getChildAt(0).findViewById(R.id.row_subtitle)).setMaxLines(4);

        binding = true;
        SwitchMaterial lock = root.findViewById(R.id.uf_lock);
        lock.setChecked(data.lockOn);
        lock.setEnabled(me.role.canManageUsers());
        binding = false;
        String info = data.lockOn
                ? "On. The app asks for a PIN when it starts and after " + AccessRules.RELOCK_AFTER_MS / 60_000
                  + " minutes in the background. Users without a PIN cannot open it."
                : "Off. Anyone holding the phone uses the app as " + me.name + ".";
        info += " The lock guards this app's screens only: the database file itself is not encrypted.";
        if (!me.role.canManageUsers()) info += " Only an administrator can change this.";
        ((TextView) root.findViewById(R.id.uf_lock_info)).setText(info);

        bindActivity(me);

        LinearLayout list = root.findViewById(R.id.uf_users);
        list.removeAllViews();
        for (UserAccount u : data.users) {
            String title = u.name + (u.id == me.id ? " (you)" : "");
            View row = Ui.row(list, R.drawable.ic_person, tile(u.role), title,
                    u.role.label + " · added " + Formats.date(Formats.dayOf(u.createdAt)),
                    u.hasPin ? "PIN set" : "No PIN");
            row.setOnClickListener(v -> showActions(u));
        }
    }

    /** FR-035 who changed what and when; shown to administrators and farm owners. */
    private void bindActivity(UserAccount me) {
        LinearLayout box = root.findViewById(R.id.uf_activity);
        box.removeAllViews();
        if (!me.role.canManageData()) {
            box.addView(Ui.caption(requireContext(), "Only administrators and farm owners can see the activity log."));
            return;
        }
        repo.loadActivity(15, new VgiRepository.Callback<List<VgiRepository.Activity>>() {
            @Override public void onResult(List<VgiRepository.Activity> items) {
                if (root == null) return;
                box.removeAllViews();
                if (items.isEmpty()) box.addView(Ui.caption(requireContext(), "No changes recorded yet."));
                java.text.DateFormat f = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT);
                for (VgiRepository.Activity a : items) {
                    Ui.row(box, R.drawable.ic_person, R.drawable.bg_tile_blue, a.action,
                            a.user + (a.role == null ? "" : " · " + a.role) + " · " + f.format(new java.util.Date(a.at)), "");
                }
                box.addView(Ui.caption(requireContext(), "The newest " + items.size() + " changes. Every saved change is logged "
                        + "with the user who made it; viewing and exporting are not."));
            }
        });
    }

    private void onLockChanged(CompoundButton b, boolean on) {
        if (binding || data == null) return;
        repo.setLock(on, new VgiRepository.Callback<Boolean>() {
            @Override public void onResult(Boolean value) {
                toast(on ? "App lock on." : "App lock off.");
                load();
            }
            @Override public void onError(Exception e) {
                toast(e.getMessage());
                load();
            }
        });
    }

    private void showActions(UserAccount u) {
        boolean me = u.id == data.current.id;
        boolean admin = data.current.role.canManageUsers();
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (!me) {
            labels.add("Use the app as " + u.name);
            actions.add(() -> switchTo(u));
        }
        if (admin) {
            labels.add("Change name or role");
            actions.add(() -> showUserDialog(u));
        }
        if (admin || me) {
            labels.add(u.hasPin ? "Change PIN" : "Set a PIN");
            actions.add(() -> showPinDialog(u));
            if (u.hasPin) {
                labels.add("Remove PIN");
                actions.add(() -> confirm("Remove the PIN of " + u.name + "? Anyone can then use the app as "
                        + u.name + " while the lock is off.", "Remove", () -> repo.removePin(u.id, done("PIN removed.", null, null, null))));
            }
        }
        if (admin && !me) {
            labels.add("Remove user");
            actions.add(() -> confirm("Remove " + u.name + "? Records they added stay.", getString(R.string.delete),
                    () -> repo.deleteUser(u.id, done("User removed.", null, null, null))));
        }
        if (labels.isEmpty()) {
            toast(AccessRules.NOT_ADMIN_MESSAGE);
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(u.name + " · " + u.role.label)
                .setItems(labels.toArray(new String[0]), (d, which) -> actions.get(which).run())
                .show();
    }

    private void switchTo(UserAccount u) {
        if (!u.hasPin) {
            if (data.lockOn) {
                toast("This user has no PIN, so they cannot open the app while the lock is on.");
                return;
            }
            confirm("Use the app as " + u.name + " (" + u.role.label + ")? " + u.name
                    + " has no PIN, so no PIN is needed.", "Switch", () -> repo.signIn(u.id, null, switched(null, null)));
            return;
        }
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pin, null);
        form.findViewById(R.id.pn_pin2_layout).setVisibility(View.GONE);
        ((TextView) form.findViewById(R.id.pn_info)).setText("Enter the PIN of " + u.name + ".");
        AlertDialog d = dialog("Use the app as " + u.name, form, "Switch");
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                repo.signIn(u.id, raw(form, R.id.pn_pin), switched(d, form)));
    }

    private VgiRepository.Callback<UserAccount> switched(@Nullable AlertDialog d, @Nullable View form) {
        return new VgiRepository.Callback<UserAccount>() {
            @Override public void onResult(UserAccount u) {
                if (d != null) d.dismiss();
                toast("Now using the app as " + u.name + " (" + u.role.label + ").");
                load();
            }
            @Override public void onError(Exception e) {
                if (form != null) Ui.formError(form, e.getMessage(), "PIN", R.id.pn_pin_layout);
                else toast(e.getMessage());
            }
        };
    }

    private void showUserDialog(@Nullable UserAccount editing) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_user, null);
        Role[] roles = Role.values();
        List<String> roleLabels = new ArrayList<>();
        for (Role r : roles) roleLabels.add(r.label);
        int[] role = {editing != null ? editing.role.ordinal() : Role.FARMER.ordinal()};
        AutoCompleteTextView roleView = form.findViewById(R.id.us_role);
        roleView.setAdapter(new ArrayAdapter<>(requireContext(), android.R.layout.simple_list_item_1, roleLabels));
        TextView rights = form.findViewById(R.id.us_rights);
        Runnable showRights = () -> rights.setText(roles[role[0]].rights);
        roleView.setText(roleLabels.get(role[0]), false);
        roleView.setOnItemClickListener((p, v, pos, id) -> { role[0] = pos; showRights.run(); });
        showRights.run();

        if (editing != null) {
            ((EditText) form.findViewById(R.id.us_name)).setText(editing.name);
            form.findViewById(R.id.us_pin_layout).setVisibility(View.GONE);
            form.findViewById(R.id.us_pin2_layout).setVisibility(View.GONE);
            form.findViewById(R.id.us_hint).setVisibility(View.GONE);
        } else {
            ((TextView) form.findViewById(R.id.us_hint)).setText("A user without a PIN can be chosen by anyone "
                    + "holding the phone, and cannot open the app while the lock is on.");
        }

        AlertDialog d = dialog(editing == null ? "Add user" : "Change " + editing.name, form, getString(R.string.save));
        Object[] map = {"match", R.id.us_pin2_layout, "PIN", R.id.us_pin_layout, "name", R.id.us_name_layout,
                "role", R.id.us_role_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = raw(form, R.id.us_name).trim();
            Role r = roles[role[0]];
            String err = AccessRules.validateUser(name, r, editing == null ? 0 : editing.id, data.users);
            String pin = raw(form, R.id.us_pin);
            if (err == null && editing == null && !pin.isEmpty()) err = AccessRules.validatePin(pin, raw(form, R.id.us_pin2));
            Ui.formError(form, err, map);
            if (err != null) return;
            if (editing == null) {
                repo.addUser(name, r, pin.isEmpty() ? null : pin, done("User added.", d, form, map));
            } else {
                repo.updateUser(editing.id, name, r, done("User saved.", d, form, map));
            }
        });
    }

    private void showPinDialog(UserAccount u) {
        View form = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_pin, null);
        ((TextView) form.findViewById(R.id.pn_info)).setText("A PIN of " + AccessRules.PIN_MIN + " to "
                + AccessRules.PIN_MAX + " digits for " + u.name + ". It is stored only as a salted hash on this phone "
                + "and cannot be shown or recovered later.");
        AlertDialog d = dialog(u.hasPin ? "Change PIN" : "Set a PIN", form, getString(R.string.save));
        Object[] map = {"match", R.id.pn_pin2_layout, "PIN", R.id.pn_pin_layout};
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String pin = raw(form, R.id.pn_pin);
            String err = AccessRules.validatePin(pin, raw(form, R.id.pn_pin2));
            Ui.formError(form, err, map);
            if (err != null) return;
            repo.setPin(u.id, pin, done("PIN saved for " + u.name + ".", d, form, map));
        });
    }

    // ---------------------------------------------------------------- helpers

    private boolean admin() {
        if (data == null) return false;
        if (!data.current.role.canManageUsers()) {
            toast(AccessRules.NOT_ADMIN_MESSAGE);
            return false;
        }
        return true;
    }

    private AlertDialog dialog(String title, View form, String positive) {
        AlertDialog d = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title)
                .setView(form)
                .setPositiveButton(positive, null)
                .setNegativeButton(R.string.cancel, null)
                .create();
        d.show();
        return d;
    }

    private void confirm(String message, String positive, Runnable action) {
        new MaterialAlertDialogBuilder(requireContext())
                .setMessage(message)
                .setPositiveButton(positive, (d, w) -> action.run())
                .setNegativeButton(R.string.cancel, null)
                .show();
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

    private static String raw(View form, int id) {
        CharSequence c = ((EditText) form.findViewById(id)).getText();
        return c == null ? "" : c.toString();
    }

    static int tile(Role r) {
        switch (r) {
            case ADMINISTRATOR: return R.drawable.bg_tile_purple;
            case FARM_OWNER: return R.drawable.bg_tile_gold;
            case READ_ONLY: return R.drawable.bg_tile_blue;
            case RESEARCHER: case STUDENT: return R.drawable.bg_tile_teal;
            default: return R.drawable.bg_tile_green;
        }
    }

    private void toast(String m) {
        if (getView() != null && m != null) Snackbar.make(getView(), m, Snackbar.LENGTH_LONG).show();
    }
}
