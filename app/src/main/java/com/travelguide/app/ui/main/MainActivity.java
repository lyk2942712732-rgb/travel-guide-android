package com.travelguide.app.ui.main;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.travelguide.app.R;
import com.travelguide.app.data.SessionManager;
import com.travelguide.app.data.TravelDbHelper;
import com.travelguide.app.ui.auth.LoginActivity;
import com.travelguide.app.ui.explore.ExploreFragment;
import com.travelguide.app.ui.map.MapFragment;
import com.travelguide.app.ui.notes.NotesFragment;
import com.travelguide.app.ui.profile.ProfileFragment;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_TARGET_TAB = "extra_target_tab";
    public static final String EXTRA_FOCUS_LAT = "extra_focus_lat";
    public static final String EXTRA_FOCUS_LNG = "extra_focus_lng";
    public static final String EXTRA_FOCUS_LABEL = "extra_focus_label";

    public static final int TAB_EXPLORE = 0;
    public static final int TAB_NOTES = 1;
    public static final int TAB_MAP = 2;
    public static final int TAB_PROFILE = 3;

    private BottomNavigationView bottomNav;
    private ExploreFragment exploreFragment;
    private NotesFragment notesFragment;
    private MapFragment mapFragment;
    private ProfileFragment profileFragment;
    private Fragment activeFragment;
    private long lastBackPressMs = 0L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (!SessionManager.isLoggedIn(this)) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottomNav);

        exploreFragment = new ExploreFragment();
        notesFragment = new NotesFragment();
        mapFragment = new MapFragment();
        profileFragment = new ProfileFragment();

        getSupportFragmentManager().beginTransaction()
                .add(R.id.fragmentContainer, profileFragment, "profile").hide(profileFragment)
                .add(R.id.fragmentContainer, mapFragment, "map").hide(mapFragment)
                .add(R.id.fragmentContainer, notesFragment, "notes").hide(notesFragment)
                .add(R.id.fragmentContainer, exploreFragment, "explore")
                .commit();
        activeFragment = exploreFragment;

        bottomNav.setOnNavigationItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_explore) {
                switchFragment(exploreFragment);
                exploreFragment.refreshMarkedStates();
                return true;
            } else if (id == R.id.nav_notes) {
                switchFragment(notesFragment);
                notesFragment.refreshNotes();
                return true;
            } else if (id == R.id.nav_map) {
                switchFragment(mapFragment);
                mapFragment.reloadAllData();
                return true;
            } else if (id == R.id.nav_profile) {
                switchFragment(profileFragment);
                profileFragment.refreshProfile();
                return true;
            }
            return false;
        });

        bottomNav.setOnNavigationItemReselectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_explore && exploreFragment != null) {
                exploreFragment.scrollToTop();
            } else if (id == R.id.nav_notes && notesFragment != null) {
                notesFragment.scrollToTop();
            } else if (id == R.id.nav_map && mapFragment != null) {
                mapFragment.recenterOnMarkers();
            }
        });

        handleTabIntent(getIntent());
        refreshMapMarkerBadge();
    }

    @Override
    public void onBackPressed() {
        if (activeFragment != exploreFragment) {
            bottomNav.setSelectedItemId(R.id.nav_explore);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackPressMs < 2000) {
            super.onBackPressed();
        } else {
            lastBackPressMs = now;
            Toast.makeText(this, "再按一次退出行迹", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshMapMarkerBadge();
    }

    public void refreshMapMarkerBadge() {
        if (bottomNav == null) return;
        long uid = SessionManager.getCurrentUserId(this);
        if (uid <= 0) return;
        int count = TravelDbHelper.getInstance(this).countMarkers(uid);
        BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.nav_map);
        badge.setBackgroundColor(getResources().getColor(R.color.accent));
        badge.setBadgeTextColor(getResources().getColor(R.color.white));
        if (count > 0) {
            badge.setVisible(true);
            badge.setNumber(count);
        } else {
            badge.setVisible(false);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleTabIntent(intent);
    }

    private void handleTabIntent(Intent intent) {
        if (intent == null) return;
        int tab = intent.getIntExtra(EXTRA_TARGET_TAB, -1);
        if (tab == TAB_MAP) {
            bottomNav.setSelectedItemId(R.id.nav_map);
            double lat = intent.getDoubleExtra(EXTRA_FOCUS_LAT, Double.NaN);
            double lng = intent.getDoubleExtra(EXTRA_FOCUS_LNG, Double.NaN);
            String label = intent.getStringExtra(EXTRA_FOCUS_LABEL);
            if (!Double.isNaN(lat) && !Double.isNaN(lng) && mapFragment != null) {
                mapFragment.focusCoordinateAndSearchNearby(lat, lng, label);
            }
        } else if (tab == TAB_NOTES) {
            bottomNav.setSelectedItemId(R.id.nav_notes);
        } else if (tab == TAB_PROFILE) {
            bottomNav.setSelectedItemId(R.id.nav_profile);
        } else if (tab == TAB_EXPLORE) {
            bottomNav.setSelectedItemId(R.id.nav_explore);
        }
    }

    public void switchToMapTab() {
        bottomNav.setSelectedItemId(R.id.nav_map);
    }

    public void switchToNotesTabMine() {
        bottomNav.setSelectedItemId(R.id.nav_notes);
        if (notesFragment != null) {
            notesFragment.selectMineFilter();
        }
    }

    public void switchToMapTabWithCity(String city, String category) {
        bottomNav.setSelectedItemId(R.id.nav_map);
        if (mapFragment != null) {
            mapFragment.setExternalCityAndCategory(city, category);
        }
    }

    public void switchToMapTabAtCoordinate(double lat, double lng, String label) {
        bottomNav.setSelectedItemId(R.id.nav_map);
        if (mapFragment != null) {
            mapFragment.focusCoordinateAndSearchNearby(lat, lng, label);
        }
    }

    private void switchFragment(Fragment target) {
        if (target == activeFragment) return;
        getSupportFragmentManager().beginTransaction()
                .hide(activeFragment)
                .show(target)
                .commit();
        activeFragment = target;
    }
}
