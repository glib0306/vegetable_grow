package com.vgi;

import android.content.Intent;
import android.os.Bundle;
import com.vgi.core.Session;
import com.vgi.feature.users.LockActivity;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.vgi.core.utilities.Formats;
import com.vgi.feature.dashboard.HomeFragment;
import com.vgi.feature.locations.LocationsFragment;
import com.vgi.feature.settings.SettingsFragment;
import com.vgi.feature.tools.ToolsHubFragment;
import com.vgi.feature.vegetables.VegetablesFragment;

/**
 * Hosts the five bottom-navigation sections. Feature screens opened from a section (crop detail,
 * cultivation plan, simulation…) are pushed on the back stack and show a back arrow in the header.
 */
public class MainActivity extends AppCompatActivity {

    public static final String ARG_TITLE = "screen_title";

    private BottomNavigationView nav;
    private TextView title;
    private TextView subtitle;
    private View back;
    private View logo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        applyTheme(Formats.prefs(this).getString("theme", "DARK"));
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        title = findViewById(R.id.header_title);
        subtitle = findViewById(R.id.header_subtitle);
        back = findViewById(R.id.header_back);
        logo = findViewById(R.id.header_logo);
        nav = findViewById(R.id.bottom_nav);

        back.setOnClickListener(v -> getSupportFragmentManager().popBackStack());
        findViewById(R.id.offline_pill).setOnClickListener(v ->
                Snackbar.make(v, R.string.offline_explained, Snackbar.LENGTH_LONG).show());

        nav.setOnItemSelectedListener(item -> {
            showSection(item.getItemId());
            return true;
        });
        nav.setOnItemReselectedListener(item -> clearStack());
        getSupportFragmentManager().addOnBackStackChangedListener(this::updateHeader);
        // FR-035: buttons that change records are hidden from a read-only user.
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(new FragmentManager.FragmentLifecycleCallbacks() {
            @Override
            public void onFragmentViewCreated(FragmentManager fm, Fragment f, View v, Bundle state) {
                com.vgi.core.ui.EditGuard.watch(v);
            }
        }, true);
        com.vgi.core.ServiceLocator.repository(this).currentUser(u -> { });

        if (savedInstanceState == null) showSection(R.id.nav_dashboard);
        else updateHeader();
    }

    @Override
    protected void onStart() {
        super.onStart();
        // FR-035: the lock screen covers the app when the lock is on and not yet opened.
        if (Session.needsUnlock(this)) startActivity(new Intent(this, LockActivity.class));
        else Session.markForeground();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) Session.markBackground();
    }

    public static void applyTheme(String theme) {
        int mode = AppCompatDelegate.MODE_NIGHT_YES;
        if ("LIGHT".equals(theme)) mode = AppCompatDelegate.MODE_NIGHT_NO;
        else if ("SYSTEM".equals(theme)) mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        if (AppCompatDelegate.getDefaultNightMode() != mode) AppCompatDelegate.setDefaultNightMode(mode);
    }

    /** Switches bottom-navigation section. */
    public void selectTab(int menuId) {
        nav.setSelectedItemId(menuId);
    }

    /** Opens a feature screen on top of the current section. */
    public void push(Fragment f, String screenTitle) {
        Bundle args = f.getArguments() != null ? f.getArguments() : new Bundle();
        args.putString(ARG_TITLE, screenTitle);
        f.setArguments(args);
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out,
                        android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.fragment_container, f)
                .addToBackStack(screenTitle)
                .commit();
    }

    private void clearStack() {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0 && !fm.isStateSaved()) {
            // Immediate, so a following commitNow() is not undone by a pending pop.
            fm.popBackStackImmediate(fm.getBackStackEntryAt(0).getId(), FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
    }

    private void showSection(int itemId) {
        section = itemId;
        clearStack();
        Fragment f;
        if (itemId == R.id.nav_locations) f = new LocationsFragment();
        else if (itemId == R.id.nav_vegetables) f = new VegetablesFragment();
        else if (itemId == R.id.nav_tools) f = new ToolsHubFragment();
        else if (itemId == R.id.nav_settings) f = new SettingsFragment();
        else f = new HomeFragment();
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, f)
                .commitNow();
        updateHeader();
    }

    /** The tab whose root screen is showing; set before the nav view updates its own selection. */
    private int section;

    private void updateHeader() {
        FragmentManager fm = getSupportFragmentManager();
        boolean nested = fm.getBackStackEntryCount() > 0;
        back.setVisibility(nested ? View.VISIBLE : View.GONE);
        logo.setVisibility(nested ? View.GONE : View.VISIBLE);
        if (nested) {
            title.setText(fm.getBackStackEntryAt(fm.getBackStackEntryCount() - 1).getName());
            subtitle.setVisibility(View.GONE);
        } else {
            // The nav's selected id is stale inside its own listener, so use the tracked section.
            int id = section != 0 ? section : nav.getSelectedItemId();
            boolean home = id == R.id.nav_dashboard || id == 0;
            int t = R.string.app_name;
            if (id == R.id.nav_locations) t = R.string.title_farm;
            else if (id == R.id.nav_vegetables) t = R.string.title_crops;
            else if (id == R.id.nav_tools) t = R.string.title_tools;
            else if (id == R.id.nav_settings) t = R.string.title_more;
            title.setText(t);
            subtitle.setVisibility(home ? View.VISIBLE : View.GONE);
        }
    }
}
