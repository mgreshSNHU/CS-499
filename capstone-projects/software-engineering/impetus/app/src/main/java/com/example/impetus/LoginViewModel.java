package com.example.impetus;

import androidx.annotation.MainThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Coordinates account operations without retaining screen references.
 */
public class LoginViewModel extends ViewModel {

    public enum Phase {
        IDLE,
        WORKING,
        FINISHED,
        FAILED
    }

    public static final class UiState {

        public final Phase phase;
        public final AuthenticationService.Result result;
        public final boolean creatingAccount;

        private UiState(
                Phase phase,
                AuthenticationService.Result result,
                boolean creatingAccount
        ) {
            this.phase = phase;
            this.result = result;
            this.creatingAccount = creatingAccount;
        }
    }

    private final AuthenticationService authenticationService;
    private final Executor executor;

    private final MutableLiveData<UiState> state =
            new MutableLiveData<>(
                    new UiState(Phase.IDLE, null, false)
            );

    public LoginViewModel(
            AuthenticationService authenticationService,
            Executor executor
    ) {
        this.authenticationService =
                Objects.requireNonNull(authenticationService);

        this.executor = Objects.requireNonNull(executor);
    }

    public LiveData<UiState> getState() {
        return state;
    }

    /**
     * Schedules one account operation.
     * Credentials are not stored in observable state.
     */
    @MainThread
    public void submit(
            String username,
            String password,
            boolean creatingAccount
    ) {
        UiState current = state.getValue();

        if (current != null) {
            if (current.phase == Phase.WORKING) {
                return;
            }

            if (current.result != null
                    && current.result.status
                    == AuthenticationService.Status.SUCCESS) {
                return;
            }
        }

        state.setValue(
                new UiState(Phase.WORKING, null, creatingAccount)
        );

        try {
            executor.execute(() -> {
                final AuthenticationService.Result result;

                try {
                    result = authenticationService.authenticate(
                            username,
                            password,
                            creatingAccount
                    );
                } catch (RuntimeException exception) {
                    state.postValue(
                            new UiState(
                                    Phase.FAILED,
                                    null,
                                    creatingAccount
                            )
                    );
                    return;
                }

                state.postValue(
                        new UiState(
                                Phase.FINISHED,
                                result,
                                creatingAccount
                        )
                );
            });
        } catch (RejectedExecutionException exception) {
            state.setValue(
                    new UiState(
                            Phase.FAILED,
                            null,
                            creatingAccount
                    )
            );
        }
    }

    /**
     * Acknowledges a displayed failure without clearing a successful login.
     */
    @MainThread
    public void clearError() {
        UiState current = state.getValue();

        if (current == null || current.phase == Phase.WORKING) {
            return;
        }

        boolean failedOperation = current.phase == Phase.FAILED;

        boolean rejectedCredentials =
                current.phase == Phase.FINISHED
                        && current.result != null
                        && current.result.status
                        != AuthenticationService.Status.SUCCESS;

        if (failedOperation || rejectedCredentials) {
            state.setValue(
                    new UiState(Phase.IDLE, null, false)
            );
        }
    }
}