package com.example.impetus;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.activity.EdgeToEdge;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Allows the user to create a new weigh-in or edit an existing weigh-in.
 * The activity stores weight, date, time, mood, and notes in the local
 * SQLite database. When a new weigh-in reaches the user's goal weight,
 * the activity can also send an SMS notification if the user has enabled
 * notifications and granted SMS permission.
 */
public class AddWeightActivity extends AppCompatActivity {

    // Application preferences
    private static final String PREFS_NAME = "ImpetusPrefs";
    private static final String KEY_USER_ID = "user_id";

    // Form controls
    private TextInputEditText editDate;
    private TextInputEditText editTime;
    private TextView textMoodValue;

    // Database and user session
    private long currentUserId;

    // Edit-mode state
    private boolean editMode = false;
    private long weighInId = -1;

    // Add Weight ViewModel
    private AddWeightViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_weight);
        HeaderInsets.applyTo(findViewById(R.id.statusBarBackground));

        currentUserId = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getLong(KEY_USER_ID, -1);

        // Prevent access to the screen when no user is logged in.
        if (currentUserId == -1) {
            Intent intent = new Intent(
                    AddWeightActivity.this,
                    LoginActivity.class
            );

            startActivity(intent);
            finish();
            return;
        }

        Intent intent = getIntent();

        editMode = intent.getBooleanExtra("EDIT_MODE", false);

        if (editMode) {
            weighInId = intent.getLongExtra("WEIGH_IN_ID", -1);
        }

        editDate = findViewById(R.id.editDate);
        editTime = findViewById(R.id.editTime);
        textMoodValue = findViewById(R.id.textMoodValue);

        setupNotesScrolling();
        setupMoodSlider();
        populateExistingEntry();
        setupToolbar();
        setupDatePicker();
        setupTimePicker();
        setupButtons();
        setupViewModel();
    }

    /**
     * Observes state from the ViewModel owned by this screen.
     */
    private void setupViewModel() {
        viewModel = new ViewModelProvider(
                this,
                ImpetusDependencies.get(this).addWeightViewModelFactory()
        ).get(AddWeightViewModel.class);

        viewModel.getSaveStatus().observe(this, status -> {
            if (status == null) {
                return;
            }

            setSaving(status == AddWeightViewModel.SaveStatus.SAVING);

            switch (status) {
                case INVALID_WEIGHT:
                    TextInputEditText editWeight =
                            findViewById(R.id.editWeight);

                    editWeight.setError(
                            getString(R.string.invalid_weight)
                    );
                    editWeight.requestFocus();
                    break;

                case SAVE_FAILED:
                    Toast.makeText(
                            this,
                            editMode
                                    ? R.string.weigh_in_update_failed
                                    : R.string.weigh_in_save_failed,
                            Toast.LENGTH_SHORT
                    ).show();
                    break;

                case SAVED:
                case SAVED_WITH_NOTIFICATION_WARNING:
                    Toast.makeText(
                            this,
                            editMode
                                    ? R.string.weigh_in_updated
                                    : R.string.weigh_in_saved,
                            Toast.LENGTH_SHORT
                    ).show();

                    if (status == AddWeightViewModel.SaveStatus
                            .SAVED_WITH_NOTIFICATION_WARNING) {
                        Toast.makeText(
                                this,
                                R.string.achievement_check_failed,
                                Toast.LENGTH_LONG
                        ).show();
                    }

                    finish();
                    break;

                default:
                    // IDLE and SAVING require no additional action.
                    break;
            }
        });
    }

    /**
     * Prevents repeated submissions while a save is running.
     */
    private void setSaving(boolean saving) {
        findViewById(R.id.buttonSaveWeight).setEnabled(!saving);
        findViewById(R.id.buttonCancel).setEnabled(!saving);
    }

    /**
     * Keeps the notes field visible when the keyboard opens.
     */
    private void setupNotesScrolling() {
        TextInputEditText editNotes = findViewById(R.id.editNotes);
        NestedScrollView scrollView = findViewById(R.id.addWeightScrollView);

        editNotes.setOnFocusChangeListener((view, hasFocus) -> {
            if (hasFocus) {
                scrollView.postDelayed(
                        () -> scrollView.smoothScrollTo(
                                0,
                                editNotes.getBottom()
                        ),
                        250
                );
            }
        });
    }

    /**
     * Configures the toolbar navigation button to close the screen.
     */
    private void setupToolbar() {
        MaterialToolbar toolbar =
                findViewById(R.id.addWeightToolbar);

        toolbar.setNavigationOnClickListener(view -> finish());
    }

    /**
     * Initializes the date field and displays a date picker when selected.
     */
    private void setupDatePicker() {
        Calendar calendar = Calendar.getInstance();

        if (!editMode) {
            editDate.setText(
                    DateFormat.getDateInstance(DateFormat.MEDIUM)
                            .format(calendar.getTime())
            );
        }

        editDate.setOnClickListener(view -> {
            DatePickerDialog dialog = new DatePickerDialog(
                    this,
                    (datePicker, year, month, dayOfMonth) -> {
                        Calendar selectedDate = Calendar.getInstance();

                        selectedDate.set(
                                year,
                                month,
                                dayOfMonth
                        );

                        editDate.setText(
                                DateFormat.getDateInstance(DateFormat.MEDIUM)
                                        .format(selectedDate.getTime())
                        );
                    },
                    calendar.get(Calendar.YEAR),
                    calendar.get(Calendar.MONTH),
                    calendar.get(Calendar.DAY_OF_MONTH)
            );

            dialog.show();
        });
    }

    /**
     * Initializes the time field and displays a time picker when selected.
     */
    private void setupTimePicker() {
        Calendar calendar = Calendar.getInstance();

        if (!editMode) {
            editTime.setText(
                    DateFormat.getTimeInstance(DateFormat.SHORT)
                            .format(calendar.getTime())
            );
        }

        editTime.setOnClickListener(view -> {
            TimePickerDialog dialog = new TimePickerDialog(
                    this,
                    (timePicker, hourOfDay, minute) -> {
                        Calendar selectedTime = Calendar.getInstance();

                        selectedTime.set(
                                Calendar.HOUR_OF_DAY,
                                hourOfDay
                        );

                        selectedTime.set(
                                Calendar.MINUTE,
                                minute
                        );

                        editTime.setText(
                                DateFormat.getTimeInstance(DateFormat.SHORT)
                                        .format(selectedTime.getTime())
                        );
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    false
            );

            dialog.show();
        });
    }

    /**
     * Updates the displayed mood value as the slider changes.
     */
    private void setupMoodSlider() {
        Slider sliderMood = findViewById(R.id.sliderMood);

        sliderMood.addOnChangeListener(
                (slider, value, fromUser) -> {
                    int moodValue = Math.round(value);

                    textMoodValue.setText(
                            getString(
                                    R.string.mood_value_format,
                                    moodValue
                            )
                    );
                }
        );
    }

    /**
     * Populates the form with the existing values when editing a weigh-in.
     */
    private void populateExistingEntry() {
        if (!editMode) {
            return;
        }

        TextInputEditText editWeight = findViewById(R.id.editWeight);
        TextInputEditText editNotes = findViewById(R.id.editNotes);
        Slider sliderMood = findViewById(R.id.sliderMood);

        Intent intent = getIntent();

        double existingWeight =
                intent.getDoubleExtra("WEIGHT", 0.0);

        String existingDate =
                intent.getStringExtra("DATE");

        String existingTime =
                intent.getStringExtra("TIME");

        int existingMood =
                intent.getIntExtra("MOOD", 5);

        String existingNotes =
                intent.getStringExtra("NOTES");

        editWeight.setText(
                String.format(
                        Locale.getDefault(),
                        "%.1f",
                        existingWeight
                )
        );

        if (existingDate != null) {
            editDate.setText(existingDate);
        }

        if (existingTime != null) {
            editTime.setText(existingTime);
        }

        sliderMood.setValue(existingMood);

        if (existingNotes != null) {
            editNotes.setText(existingNotes);
        }
    }

    /**
     * Configures the Cancel and Save buttons for the weigh-in form.
     */
    private void setupButtons() {
        findViewById(R.id.buttonCancel)
                .setOnClickListener(view -> finish());

        findViewById(R.id.buttonSaveWeight)
                .setOnClickListener(view -> saveWeighIn());
    }

    /**
     * Collects form input and submits it to the ViewModel.
     */
    private void saveWeighIn() {
        TextInputEditText editWeight = findViewById(R.id.editWeight);
        TextInputEditText editNotes = findViewById(R.id.editNotes);
        Slider sliderMood = findViewById(R.id.sliderMood);

        String weightText = editWeight.getText() == null
                ? ""
                : editWeight.getText().toString().trim();

        if (weightText.isEmpty()) {
            editWeight.setError(
                    getString(R.string.weight_required)
            );
            editWeight.requestFocus();
            return;
        }

        String date = editDate.getText() == null
                ? ""
                : editDate.getText().toString();

        String time = editTime.getText() == null
                ? ""
                : editTime.getText().toString();

        String notes = editNotes.getText() == null
                ? ""
                : editNotes.getText().toString().trim();

        viewModel.saveWeighIn(
                currentUserId,
                editMode,
                weighInId,
                weightText,
                date,
                time,
                Math.round(sliderMood.getValue()),
                notes
        );
    }
}