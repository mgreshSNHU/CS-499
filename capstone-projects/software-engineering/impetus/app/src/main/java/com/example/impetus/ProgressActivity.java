package com.example.impetus;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.EdgeToEdge;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Displays the user's weight-tracking progress.
 */
public class ProgressActivity extends AppCompatActivity {

    // Application preferences
    private static final String PREFS_NAME = "ImpetusPrefs";
    private static final String KEY_USER_ID = "user_id";

    // Database and user session
    private long currentUserId;

    private WeightHistoryViewModel viewModel;

    // Progress summary controls
    private TextView textStartingWeight;
    private TextView textCurrentWeight;
    private TextView textGoalWeight;
    private TextView textTotalChange;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_progress);
        HeaderInsets.applyTo(findViewById(R.id.statusBarBackground));

        currentUserId = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getLong(KEY_USER_ID, -1);

        // Prevent access to the progress screen when no user is logged in.
        if (currentUserId == -1) {
            Intent intent = new Intent(
                    ProgressActivity.this,
                    LoginActivity.class
            );

            startActivity(intent);
            finish();
            return;
        }

        initializeViews();
        setupBottomNavigation();
        setupViewModel();
    }

    /**
     * Initializes the controls used to display progress statistics.
     */
    private void initializeViews() {
        textStartingWeight =
                findViewById(R.id.textStartingWeight);

        textCurrentWeight =
                findViewById(R.id.textCurrentWeight);

        textGoalWeight =
                findViewById(R.id.textProgressGoalWeight);

        textTotalChange =
                findViewById(R.id.textTotalChange);
    }

    private void setupViewModel() {
        viewModel = new ViewModelProvider(
                this,
                ImpetusDependencies.get(this)
                        .weightHistoryViewModelFactory(currentUserId)
        ).get(WeightHistoryViewModel.class);

        viewModel.getState().observe(this, state -> {
            if (state == null) {
                return;
            }

            if (state.data != null) {
                renderProgress(state.data);
            }

            if (state.error != WeightHistoryViewModel.Error.NONE) {
                viewModel.clearError();

                Toast.makeText(
                        this,
                        R.string.weight_history_load_failed,
                        Toast.LENGTH_LONG
                ).show();
            }
        });
    }

    /**
     * Formats the prepared progress data for display.
     */
    private void renderProgress(WeightHistoryData data) {
        WeightChartView weightChart =
                findViewById(R.id.weightChart);

        weightChart.setWeights(data.chartWeights);

        findViewById(R.id.cardGoalReached).setVisibility(
                data.goalReached ? View.VISIBLE : View.GONE
        );

        if (data.currentEntry == null) {
            textStartingWeight.setText(R.string.not_available);
            textCurrentWeight.setText(R.string.not_available);
            textTotalChange.setText(R.string.not_available);
        } else {
            textStartingWeight.setText(
                    getString(
                            R.string.weight_with_unit_format,
                            data.startingEntry.getWeight()
                    )
            );

            textCurrentWeight.setText(
                    getString(
                            R.string.weight_with_unit_format,
                            data.currentEntry.getWeight()
                    )
            );

            textTotalChange.setText(
                    getString(
                            R.string.weight_change_format,
                            data.totalChange
                    )
            );
        }

        textGoalWeight.setText(
                data.goalWeight > 0
                        ? getString(
                        R.string.weight_with_unit_format,
                        data.goalWeight
                )
                        : getString(R.string.not_set)
        );
    }

    /**
     * Configures navigation between the primary application screens.
     */
    private void setupBottomNavigation() {
        BottomNavigationView bottomNavigation =
                findViewById(R.id.bottomNavigation);

        bottomNavigation.setSelectedItemId(
                R.id.navigationProgress
        );

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.navigationHome) {
                startActivity(
                        new Intent(
                                ProgressActivity.this,
                                DashboardActivity.class
                        )
                );

                finish();
                return true;
            }

            if (itemId == R.id.navigationProgress) {
                return true;
            }

            if (itemId == R.id.navigationHistory) {
                startActivity(
                        new Intent(
                                ProgressActivity.this,
                                HistoryActivity.class
                        )
                );

                finish();
                return true;
            }

            if (itemId == R.id.navigationSettings) {
                startActivity(
                        new Intent(
                                ProgressActivity.this,
                                SettingsActivity.class
                        )
                );

                finish();
                return true;
            }

            return false;
        });
    }

    /**
     * Refreshes progress information whenever the user returns
     * to this screen.
     */
    @Override
    protected void onResume() {
        super.onResume();

        if (viewModel != null) {
            viewModel.refresh();
        }
    }
}