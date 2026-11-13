package com.example.impetus;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.textfield.TextInputEditText;

/**
 * Displays account input, observes authentication state,
 * and navigates after successful authentication.
 */
public class LoginActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "ImpetusPrefs";
    private static final String KEY_USER_ID = "user_id";

    private TextInputEditText editUsername;
    private TextInputEditText editPassword;

    private LoginViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        setupWindowInsets();

        editUsername = findViewById(R.id.editUsername);
        editPassword = findViewById(R.id.editPassword);

        findViewById(R.id.buttonLogin)
                .setOnClickListener(view -> submit(false));

        findViewById(R.id.buttonCreateAccount)
                .setOnClickListener(view -> submit(true));

        setupViewModel();
    }

    private void setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main),
                (view, insets) -> {
                    Insets systemBars = insets.getInsets(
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
     * Observes the operation without owning its background execution.
     */
    private void setupViewModel() {
        viewModel = new ViewModelProvider(
                this,
                ImpetusDependencies.get(this).loginViewModelFactory()
        ).get(LoginViewModel.class);

        viewModel.getState().observe(this, state -> {
            if (state == null) {
                return;
            }

            setAuthenticationBusy(
                    state.phase == LoginViewModel.Phase.WORKING
            );

            if (state.phase == LoginViewModel.Phase.FAILED) {
                viewModel.clearError();

                Toast.makeText(
                        this,
                        R.string.account_operation_failed,
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            if (state.phase == LoginViewModel.Phase.FINISHED
                    && state.result != null) {
                handleAuthenticationResult(
                        state.result,
                        state.creatingAccount
                );
            }
        });
    }

    /**
     * Collects credentials without changing password characters.
     */
    private void submit(boolean creatingAccount) {
        String username = editUsername.getText() == null
                ? ""
                : editUsername.getText().toString();

        String password = editPassword.getText() == null
                ? ""
                : editPassword.getText().toString();

        editUsername.setError(null);
        editPassword.setError(null);

        viewModel.submit(username, password, creatingAccount);
    }

    /**
     * Converts service results into field errors or navigation.
     */
    private void handleAuthenticationResult(
            AuthenticationService.Result result,
            boolean creatingAccount
    ) {
        switch (result.status) {
            case USERNAME_REQUIRED:
                editUsername.setError(
                        getString(R.string.username_required)
                );
                editUsername.requestFocus();
                break;

            case PASSWORD_REQUIRED:
                editPassword.setError(
                        getString(R.string.password_required)
                );
                editPassword.requestFocus();
                break;

            case PASSWORD_TOO_SHORT:
                editPassword.setError(
                        getString(R.string.password_too_short)
                );
                editPassword.requestFocus();
                break;

            case INVALID_CREDENTIALS:
                Toast.makeText(
                        this,
                        R.string.invalid_credentials,
                        Toast.LENGTH_SHORT
                ).show();
                break;

            case USERNAME_EXISTS:
                Toast.makeText(
                        this,
                        R.string.username_exists,
                        Toast.LENGTH_SHORT
                ).show();
                break;

            case SUCCESS:
                saveLoggedInUser(result.userId);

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
                return;
        }

        viewModel.clearError();
    }

    private void setAuthenticationBusy(boolean busy) {
        findViewById(R.id.buttonLogin).setEnabled(!busy);
        findViewById(R.id.buttonCreateAccount).setEnabled(!busy);

        editUsername.setEnabled(!busy);
        editPassword.setEnabled(!busy);
    }

    private void saveLoggedInUser(long userId) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putLong(KEY_USER_ID, userId)
                .apply();
    }
}