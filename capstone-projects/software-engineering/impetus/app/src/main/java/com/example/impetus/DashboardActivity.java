package com.example.impetus;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Typeface;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.time.LocalTime;

/**
 * Displays the main Impetus dashboard.
 */
public class DashboardActivity extends AppCompatActivity {

    // Application preferences
    private static final String PREFS_NAME = "ImpetusPrefs";
    private static final String KEY_USER_ID = "user_id";

    // Dashboard data
    private final List<WeighInEntry> weighInEntries =
            new ArrayList<>();

    private WeighInAdapter weighInAdapter;

    private DashboardViewModel viewModel;
    private long currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_dashboard);
        HeaderInsets.applyTo(findViewById(R.id.statusBarBackground));

        TextView currentWeight = findViewById(R.id.textDashboardCurrentWeight);
        currentWeight.setTypeface(
                Typeface.create(currentWeight.getTypeface(), 900, false)
        );

        currentUserId = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getLong(KEY_USER_ID, -1);

        // Return to login if no authenticated user is available.
        if (currentUserId == -1) {
            Intent intent = new Intent(
                    DashboardActivity.this,
                    LoginActivity.class
            );

            startActivity(intent);
            finish();
            return;
        }

        setupRecentWeighIns();
        setupAddWeightButton();
        setupSeeAllButton();
        setupProfileButton();
        setupBottomNavigation();

        setupViewModel();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.main);
        View statusBarBackground = findViewById(R.id.statusBarBackground);

        ViewCompat.setOnApplyWindowInsetsListener(root, (view, windowInsets) -> {
            Insets topInsets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.statusBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );

            var layoutParams = statusBarBackground.getLayoutParams();
            if (layoutParams.height != topInsets.top) {
                layoutParams.height = topInsets.top;
                statusBarBackground.setLayoutParams(layoutParams);
            }

            return windowInsets;
        });

        ViewCompat.requestApplyInsets(root);
    }

    /**
     * Configures the RecyclerView that displays the three most recent
     * weigh-ins on the dashboard.
     */
    private void setupRecentWeighIns() {
        RecyclerView recyclerView =
                findViewById(R.id.recyclerRecentWeighIns);

        weighInAdapter = new WeighInAdapter(
                weighInEntries,

                // Open the selected record in edit mode.
                position -> openWeighInForEdit(
                        weighInEntries.get(position)
                ),

                // Delete the selected record from SQLite.
                this::deleteWeighIn
        );

        recyclerView.setLayoutManager(
                new LinearLayoutManager(this)
        );

        recyclerView.setAdapter(weighInAdapter);
        recyclerView.setNestedScrollingEnabled(false);
    }

    /**
     * Opens an existing weigh-in in AddWeightActivity for editing.
     */
    private void openWeighInForEdit(WeighInEntry entry) {
        Intent intent = new Intent(
                DashboardActivity.this,
                AddWeightActivity.class
        );

        intent.putExtra("EDIT_MODE", true);
        intent.putExtra("WEIGH_IN_ID", entry.getId());
        intent.putExtra("WEIGHT", entry.getWeight());
        intent.putExtra("DATE", entry.getDate());
        intent.putExtra("TIME", entry.getTime());
        intent.putExtra("MOOD", entry.getMood());
        intent.putExtra("NOTES", entry.getNotes());

        startActivity(intent);
    }

    /**
     * Requests deletion through the ViewModel.
     */
    private void deleteWeighIn(int position) {
        DashboardViewModel.UiState current =
                viewModel.getState().getValue();

        if (current == null
                || current.busy
                || position < 0
                || position >= weighInEntries.size()) {
            return;
        }

        viewModel.deleteWeighIn(
                weighInEntries.get(position).getId()
        );
    }

    /**
     * Renders dashboard snapshots and reports operation failures.
     */
    @SuppressLint("NotifyDataSetChanged")
    private void setupViewModel() {
        viewModel = new ViewModelProvider(
                this,
                ImpetusDependencies.get(this)
                        .dashboardViewModelFactory(currentUserId)
        ).get(DashboardViewModel.class);

        viewModel.getState().observe(this, state -> {
            if (state == null) {
                return;
            }

            findViewById(R.id.fabAddWeight)
                    .setEnabled(!state.busy);

            if (state.data != null) {
                weighInEntries.clear();
                weighInEntries.addAll(state.data.recentEntries);
                weighInAdapter.notifyDataSetChanged();

                updateDashboardSummary(state.data);
                updateUserProfile(state.data);
            }

            if (state.error != DashboardViewModel.Error.NONE) {
                int message = state.error
                        == DashboardViewModel.Error.DELETE_FAILED
                        ? R.string.dashboard_delete_failed
                        : R.string.dashboard_load_failed;

                viewModel.clearError();

                Toast.makeText(
                        this,
                        message,
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    /**
     * Opens the Add Weight screen.
     */
    private void setupAddWeightButton() {
        findViewById(R.id.fabAddWeight)
                .setOnClickListener(view -> {
                    Intent intent = new Intent(
                            DashboardActivity.this,
                            AddWeightActivity.class
                    );

                    startActivity(intent);
                });
    }

    /**
     * Opens the complete weigh-in history.
     */
    private void setupSeeAllButton() {
        findViewById(R.id.buttonSeeAll)
                .setOnClickListener(view -> {
                    Intent intent = new Intent(
                            DashboardActivity.this,
                            HistoryActivity.class
                    );

                    startActivity(intent);
                });
    }

    /**
     * Opens Settings when the profile avatar is selected.
     */
    private void setupProfileButton() {
        findViewById(R.id.profileAvatar)
                .setOnClickListener(view -> {
                    Intent intent = new Intent(
                            DashboardActivity.this,
                            SettingsActivity.class
                    );

                    startActivity(intent);
                });
    }

    /**
     * Configures navigation between the primary application screens.
     */
    private void setupBottomNavigation() {
        BottomNavigationView bottomNavigation =
                findViewById(R.id.bottomNavigation);

        bottomNavigation.setSelectedItemId(
                R.id.navigationHome
        );

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.navigationHome) {
                return true;
            }

            if (itemId == R.id.navigationProgress) {
                startActivity(
                        new Intent(
                                DashboardActivity.this,
                                ProgressActivity.class
                        )
                );

                finish();
                return true;
            }

            if (itemId == R.id.navigationHistory) {
                startActivity(
                        new Intent(
                                DashboardActivity.this,
                                HistoryActivity.class
                        )
                );

                return true;
            }

            if (itemId == R.id.navigationSettings) {
                startActivity(
                        new Intent(
                                DashboardActivity.this,
                                SettingsActivity.class
                        )
                );

                return true;
            }

            return false;
        });
    }

    /**
     * Displays values prepared by the ViewModel and services.
     */
    private void updateDashboardSummary(DashboardData data) {
        TextView textCurrentWeight =
                findViewById(R.id.textDashboardCurrentWeight);
        TextView textGoalWeight =
                findViewById(R.id.textDashboardGoalWeight);
        TextView textRemainingWeight =
                findViewById(R.id.textDashboardRemainingWeight);
        TextView textProgressPercent =
                findViewById(R.id.textDashboardProgressPercent);
        TextView textWeeklyChange =
                findViewById(R.id.textDashboardWeeklyChange);
        TextView textTrackingStreak =
                findViewById(R.id.textDashboardTrackingStreak);
        TextView textMood =
                findViewById(R.id.textDashboardMood);
        TextView lastLogged = findViewById(R.id.textDashboardLastLogged);
        if (data.currentEntry == null) {
            lastLogged.setVisibility(View.GONE);
        } else {
            lastLogged.setText(getString(
                    R.string.dashboard_last_logged,
                    data.currentEntry.getDate()
            ));
            lastLogged.setVisibility(View.VISIBLE);
        }

        LinearProgressIndicator linearProgress =
                findViewById(R.id.linearGoalProgress);

        textGoalWeight.setText(
                data.goalWeight > 0
                        ? getString(
                        R.string.weight_with_unit_format,
                        data.goalWeight
                )
                        : getString(R.string.not_set)
        );

        if (data.currentEntry == null) {
            textCurrentWeight.setText(R.string.not_available);
            textRemainingWeight.setText(R.string.not_available);
            textMood.setText(R.string.not_available);
            textWeeklyChange.setText(R.string.not_available);
            textTrackingStreak.setText(R.string.not_available);
        } else {
            textCurrentWeight.setText(
                    getString(
                            R.string.weight_number_format,
                            data.currentEntry.getWeight()
                    )
            );

            textMood.setText(
                    getString(
                            R.string.mood_score_format,
                            data.currentEntry.getMood()
                    )
            );

            textWeeklyChange.setText(
                    getString(
                            R.string.weight_change_format,
                            data.weeklyChange
                    )
            );

            textTrackingStreak.setText(
                    getResources().getQuantityString(
                            R.plurals.tracking_streak_days,
                            data.trackingStreak,
                            data.trackingStreak
                    )
            );

            textRemainingWeight.setText(
                    data.goalWeight > 0
                            ? getString(
                            R.string.weight_with_unit_format,
                            data.remainingWeight
                    )
                            : getString(R.string.not_available)
            );
        }

        textProgressPercent.setText(
                getString(
                        R.string.dashboard_goal_percent,
                        data.progressPercent
                )
        );

        linearProgress.setProgress(data.progressPercent);

        findViewById(R.id.cardGoalReached).setVisibility(
                data.goalReached ? View.VISIBLE : View.GONE
        );
    }

    /**
     * Selects a greeting using the device's local time.
     */
    private void updateGreeting() {
        int hour = LocalTime.now().getHour();
        int greeting;

        if (hour < 12) {
            greeting = R.string.dashboard_greeting_morning;
        } else if (hour < 17) {
            greeting = R.string.dashboard_greeting;
        } else {
            greeting = R.string.dashboard_greeting_evening;
        }

        TextView greetingView =
                findViewById(R.id.textDashboardGreeting);

        greetingView.setText(greeting);
    }

    /**
     * Loads the user's name and generates initials for the profile avatar.
     */
    private void updateUserProfile(DashboardData data) {
        TextView textUsername =
                findViewById(R.id.textDashboardUsername);

        TextView textProfileInitials =
                findViewById(R.id.textProfileInitials);

        String username = data.username.trim();

        if (username.isEmpty()) {
            textUsername.setText(R.string.welcome);
            textProfileInitials.setText(R.string.unknown_initial);
            return;
        }

        textUsername.setText(username);

        String[] parts =
                username.trim().split("\\s+");

        String initials;

        if (parts.length >= 2) {
            initials =
                    (
                            parts[0].charAt(0)
                                    + parts[parts.length - 1]
                                    .substring(0, 1)
                    ).toUpperCase(Locale.getDefault());
        } else {
            initials =
                    username.substring(0, 1)
                            .toUpperCase(Locale.getDefault());
        }

        textProfileInitials.setText(initials);
    }

    /**
     * Refreshes dashboard data when returning to this screen.
     */
    @Override
    protected void onResume() {
        super.onResume();

        updateGreeting();

        if (viewModel != null) {
            viewModel.refresh();
        }
    }
}