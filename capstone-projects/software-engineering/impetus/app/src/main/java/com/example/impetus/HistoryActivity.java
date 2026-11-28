package com.example.impetus;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.EdgeToEdge;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays the user's complete weigh-in history.
 */
public class HistoryActivity extends AppCompatActivity {

    // Application preferences
    private static final String PREFS_NAME = "ImpetusPrefs";
    private static final String KEY_USER_ID = "user_id";

    // History data
    private final List<WeighInEntry> weighInEntries =
            new ArrayList<>();

    private WeightHistoryViewModel viewModel;
    private HistoryAdapter historyAdapter;
    private long currentUserId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_history);
        HeaderInsets.applyTo(findViewById(R.id.statusBarBackground));

        currentUserId = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getLong(KEY_USER_ID, -1);

        // Prevent access to the history screen when no user is logged in.
        if (currentUserId == -1) {
            Intent intent = new Intent(
                    HistoryActivity.this,
                    LoginActivity.class
            );

            startActivity(intent);
            finish();
            return;
        }


        setupRecyclerView();
        setupBottomNavigation();
        setupViewModel();
    }

    /**
     * Configures the RecyclerView used to display all saved weigh-ins.
     */
    private void setupRecyclerView() {
        RecyclerView recyclerView =
                findViewById(R.id.recyclerHistory);

        historyAdapter = new HistoryAdapter(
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

        recyclerView.setAdapter(historyAdapter);
    }

    /**
     * Opens an existing weigh-in in AddWeightActivity for editing.
     */
    private void openWeighInForEdit(WeighInEntry entry) {
        Intent intent = new Intent(
                HistoryActivity.this,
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

    private void deleteWeighIn(int position) {
        WeightHistoryViewModel.UiState current =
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

    @android.annotation.SuppressLint("NotifyDataSetChanged")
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
                weighInEntries.clear();
                weighInEntries.addAll(state.data.entries);
                historyAdapter.notifyDataSetChanged();
            }

            if (state.error != WeightHistoryViewModel.Error.NONE) {
                int message = state.error
                        == WeightHistoryViewModel.Error.DELETE_FAILED
                        ? R.string.weight_history_delete_failed
                        : R.string.weight_history_load_failed;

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
     * Configures navigation between the primary application screens.
     */
    private void setupBottomNavigation() {
        BottomNavigationView bottomNavigation =
                findViewById(R.id.bottomNavigation);

        bottomNavigation.setSelectedItemId(
                R.id.navigationHistory
        );

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.navigationHome) {
                startActivity(
                        new Intent(
                                HistoryActivity.this,
                                DashboardActivity.class
                        )
                );

                finish();
                return true;
            }

            if (itemId == R.id.navigationProgress) {
                startActivity(
                        new Intent(
                                HistoryActivity.this,
                                ProgressActivity.class
                        )
                );

                finish();
                return true;
            }

            if (itemId == R.id.navigationHistory) {
                return true;
            }

            if (itemId == R.id.navigationSettings) {
                startActivity(
                        new Intent(
                                HistoryActivity.this,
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
     * Refreshes the history whenever the user returns from another screen,
     * such as after editing a weigh-in.
     */
    @Override
    protected void onResume() {
        super.onResume();

        if (viewModel != null) {
            viewModel.refresh();
        }
    }
}