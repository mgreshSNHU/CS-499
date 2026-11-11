package com.example.impetus;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.textfield.TextInputEditText;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Handles user authentication and account creation.
 */
public class LoginActivity extends AppCompatActivity {

    // Application preferences
    private static final String PREFS_NAME = "ImpetusPrefs";
    private static final String KEY_USER_ID = "user_id";

    // Login controls
    private TextInputEditText editUsername;
    private TextInputEditText editPassword;

    // Database
    private DatabaseHelper databaseHelper;
    private final ExecutorService authenticationExecutor =
            Executors.newSingleThreadExecutor();
    private boolean authenticationBusy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        databaseHelper = new DatabaseHelper(this);

        setupWindowInsets();
        initializeViews();
        setupLoginButton();
        setupCreateAccountButton();
    }

    /**
     * Applies system bar spacing when edge-to-edge display is enabled.
     */
    private void setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (view, insets) -> {
                    Insets systemBars =
                            insets.getInsets(
                                    WindowInsetsCompat.Type.systemBars()
                            );

                    view.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            systemBars.bottom
                    );

                    return insets;
                }
        );
    }

    /**
     * Initializes the controls used by the login screen.
     */
    private void initializeViews() {
        editUsername = findViewById(R.id.editUsername);
        editPassword = findViewById(R.id.editPassword);
    }

    /**
     * Configures authentication for existing users.
     */
    private void setupLoginButton() {
        findViewById(R.id.buttonLogin)
                .setOnClickListener(view -> loginUser());
    }

    /**
     * Validates credentials before starting background authentication.
     */
    private void loginUser() {
        String username = getUsernameInput();
        String password = getPasswordInput();

        if (hasInvalidRequiredFields(username, password)) {
            return;
        }

        submitAccountOperation(username, password, false);
    }

    /**
     * Configures creation of new Impetus accounts.
     */
    private void setupCreateAccountButton() {
        findViewById(R.id.buttonCreateAccount)
                .setOnClickListener(view -> createAccount());
    }

    /**
     * Validates credentials before starting background registration.
     */
    private void createAccount() {
        String username = getUsernameInput();
        String password = getPasswordInput();

        if (hasInvalidRequiredFields(username, password)) {
            return;
        }

        if (password.length() < 6) {
            editPassword.setError(
                    getString(R.string.password_too_short)
            );
            editPassword.requestFocus();
            return;
        }

        submitAccountOperation(username, password, true);
    }

    /**
     * Returns the trimmed username entered by the user.
     */
    private String getUsernameInput() {
        return editUsername.getText() == null
                ? ""
                : editUsername.getText()
                .toString()
                .trim();
    }

    /**
     * Returns the password entered by the user.
     */
    private String getPasswordInput() {
        return editPassword.getText() == null
                ? ""
                : editPassword.getText()
                .toString();
    }

    /**
     * Checks whether either required credential field is missing.
     */
    private boolean hasInvalidRequiredFields(
            String username,
            String password
    ) {
        if (username.isEmpty()) {
            editUsername.setError(
                    getString(R.string.username_required)
            );

            editUsername.requestFocus();
            return true;
        }

        if (password.isEmpty()) {
            editPassword.setError(
                    getString(R.string.password_required)
            );

            editPassword.requestFocus();
            return true;
        }

        return false;
    }

    /**
     * Stores the authenticated user ID for use across the application.
     */
    private void saveLoggedInUser(long userId) {
        getSharedPreferences(
                PREFS_NAME,
                MODE_PRIVATE
        )
                .edit()
                .putLong(KEY_USER_ID, userId)
                .apply();
    }

    /**
     * Performs database and password work away from the UI thread.
     */
    private void submitAccountOperation(
            String username,
            String password,
            boolean creatingAccount
    ) {
        if (authenticationBusy) {
            return;
        }

        setAuthenticationBusy(true);

        authenticationExecutor.execute(() -> {
            final long userId;

            try {
                userId = creatingAccount
                        ? databaseHelper.createUser(username, password)
                        : databaseHelper.authenticateUser(username, password);
            } catch (RuntimeException exception) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    setAuthenticationBusy(false);

                    Toast.makeText(
                            this,
                            R.string.account_operation_failed,
                            Toast.LENGTH_LONG
                    ).show();
                });

                return;
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }

                setAuthenticationBusy(false);

                if (userId == -1) {
                    Toast.makeText(
                            this,
                            creatingAccount
                                    ? R.string.username_exists
                                    : R.string.invalid_credentials,
                            Toast.LENGTH_SHORT
                    ).show();

                    return;
                }

                saveLoggedInUser(userId);

                if (creatingAccount) {
                    Toast.makeText(
                            this,
                            R.string.account_created,
                            Toast.LENGTH_SHORT
                    ).show();
                }

                Intent intent = new Intent(
                        LoginActivity.this,
                        creatingAccount
                                ? SmsPermissionActivity.class
                                : DashboardActivity.class
                );

                startActivity(intent);
                finish();
            });
        });
    }

    /**
     * Prevents overlapping account requests.
     */
    private void setAuthenticationBusy(boolean busy) {
        authenticationBusy = busy;

        findViewById(R.id.buttonLogin).setEnabled(!busy);
        findViewById(R.id.buttonCreateAccount).setEnabled(!busy);

        editUsername.setEnabled(!busy);
        editPassword.setEnabled(!busy);
    }

    /**
     * Closes the helper after any queued database operation finishes.
     */
    @Override
    protected void onDestroy() {
        authenticationExecutor.execute(() -> databaseHelper.close());
        authenticationExecutor.shutdown();

        super.onDestroy();
    }
}