package com.vgi.feature.users;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.vgi.R;
import com.vgi.core.ServiceLocator;
import com.vgi.core.Session;
import com.vgi.core.ui.Ui;
import com.vgi.data.repository.VgiRepository;
import com.vgi.domain.models.AccessOverview;
import com.vgi.domain.models.UserAccount;

import java.util.ArrayList;
import java.util.List;

/**
 * FR-035 the app lock. Shown over the app when the lock is on; only users with a PIN are listed.
 * Back leaves the app instead of reaching the screens behind the lock.
 */
public class LockActivity extends AppCompatActivity {

    private VgiRepository repo;
    private final List<UserAccount> users = new ArrayList<>();
    private int chosen = -1;
    private View form;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lock);
        form = findViewById(android.R.id.content);
        repo = ServiceLocator.repository(this);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { moveTaskToBack(true); }
        });
        findViewById(R.id.lk_unlock).setOnClickListener(v -> unlock());
        ((EditText) findViewById(R.id.lk_pin)).setOnEditorActionListener((v, action, e) -> {
            if (action == EditorInfo.IME_ACTION_DONE || (e != null && e.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                unlock();
                return true;
            }
            return false;
        });
        findViewById(R.id.lk_forgot).setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle("Forgot the PIN?")
                .setMessage("A PIN cannot be recovered: only a salted hash of it is kept, on this phone. "
                        + "An administrator can open the app and set a new PIN for you in Settings → Users & Access.\n\n"
                        + "If no administrator remembers a PIN, the only way back in is to clear this app's storage in "
                        + "Android settings, which deletes all VGI records on the phone. A backup copy saved outside the "
                        + "app (Settings → Save Copy) can then be restored, but it brings back the same users and PINs.")
                .setPositiveButton(R.string.ok, null)
                .show());
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Session.needsUnlock(this)) finish();   // Unlocked elsewhere, or the lock was turned off.
    }

    private void load() {
        repo.loadAccess(new VgiRepository.Callback<AccessOverview>() {
            @Override public void onResult(AccessOverview a) {
                users.clear();
                for (UserAccount u : a.users) if (u.hasPin) users.add(u);
                if (users.isEmpty()) {
                    // A restored database may hold no PINs; the lock cannot work without one.
                    Session.setLockOn(LockActivity.this, false);
                    new MaterialAlertDialogBuilder(LockActivity.this)
                            .setMessage("No user in this database has a PIN, so the app lock has been turned off.")
                            .setPositiveButton(R.string.ok, (d, w) -> finish())
                            .setCancelable(false)
                            .show();
                    return;
                }
                List<String> labels = new ArrayList<>();
                chosen = 0;
                for (int i = 0; i < users.size(); i++) {
                    UserAccount u = users.get(i);
                    labels.add(u.name + " · " + u.role.label);
                    if (u.id == a.current.id) chosen = i;
                }
                AutoCompleteTextView pick = findViewById(R.id.lk_user);
                pick.setAdapter(new ArrayAdapter<>(LockActivity.this, android.R.layout.simple_list_item_1, labels));
                pick.setText(labels.get(chosen), false);
                pick.setOnItemClickListener((p, v, pos, id) -> chosen = pos);
            }
            @Override public void onError(Exception e) { showError(e.getMessage()); }
        });
    }

    private void unlock() {
        if (chosen < 0) return;
        EditText pin = findViewById(R.id.lk_pin);
        String typed = pin.getText() == null ? "" : pin.getText().toString();
        repo.signIn(users.get(chosen).id, typed, new VgiRepository.Callback<UserAccount>() {
            @Override public void onResult(UserAccount u) { finish(); }
            @Override public void onError(Exception e) {
                pin.setText("");
                showError(e.getMessage());
            }
        });
    }

    private void showError(String message) {
        Ui.formError(form, message, "PIN", R.id.lk_pin_layout);
    }
}
