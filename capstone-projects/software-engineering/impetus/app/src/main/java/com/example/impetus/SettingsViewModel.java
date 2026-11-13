package com.example.impetus;

import androidx.annotation.MainThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.LongConsumer;
import java.util.function.Supplier;

/**
 * Coordinates settings operations without retaining screen references.
 */
public class SettingsViewModel extends ViewModel {

    public enum Notice {
        NONE,
        INVALID_GOAL,
        USERNAME_REQUIRED,
        USERNAME_EXISTS,
        SAVE_FAILED,
        LOAD_FAILED,
        GOAL_CHECK_FAILED,
        SAVED_REFRESH_FAILED
    }

    public static final class UiState {

        public final boolean busy;
        public final SettingsService.Data data;
        public final Notice notice;

        private UiState(
                boolean busy,
                SettingsService.Data data,
                Notice notice
        ) {
            this.busy = busy;
            this.data = data;
            this.notice = notice;
        }
    }

    private final SettingsService settingsService;
    private final LongConsumer achievementCheck;
    private final Executor executor;
    private final long userId;

    private final MutableLiveData<UiState> state =
            new MutableLiveData<>(
                    new UiState(false, null, Notice.NONE)
            );

    public SettingsViewModel(
            SettingsService settingsService,
            LongConsumer achievementCheck,
            Executor executor,
            long userId
    ) {
        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "A valid user ID is required."
            );
        }

        this.settingsService =
                Objects.requireNonNull(settingsService);

        this.achievementCheck =
                Objects.requireNonNull(achievementCheck);

        this.executor = Objects.requireNonNull(executor);
        this.userId = userId;
    }

    public LiveData<UiState> getState() {
        return state;
    }

    @MainThread
    public void refresh() {
        runOperation(null, false);
    }

    @MainThread
    public void saveGoal(String goalText) {
        runOperation(
                () -> settingsService.saveGoal(userId, goalText),
                true
        );
    }

    @MainThread
    public void saveProfile(String username, String phoneNumber) {
        runOperation(
                () -> settingsService.saveProfile(
                        userId,
                        username,
                        phoneNumber
                ),
                false
        );
    }

    @MainThread
    public void clearNotice() {
        UiState current = state.getValue();

        if (current != null && current.notice != Notice.NONE) {
            state.setValue(
                    new UiState(
                            current.busy,
                            current.data,
                            Notice.NONE
                    )
            );
        }
    }

    @MainThread
    private void runOperation(
            Supplier<SettingsService.Result> update,
            boolean evaluateGoal
    ) {
        UiState current = state.getValue();

        if (current != null && current.busy) {
            return;
        }

        SettingsService.Data previousData =
                current == null ? null : current.data;

        state.setValue(
                new UiState(true, previousData, Notice.NONE)
        );

        try {
            executor.execute(() -> {
                final SettingsService.Result result;

                try {
                    result = update == null
                            ? SettingsService.Result.SUCCESS
                            : update.get();
                } catch (RuntimeException exception) {
                    state.postValue(
                            new UiState(
                                    false,
                                    previousData,
                                    Notice.SAVE_FAILED
                            )
                    );
                    return;
                }

                boolean saved =
                        update != null
                                && result == SettingsService.Result.SUCCESS;

                Notice notice = noticeFor(result);

                if (saved && evaluateGoal) {
                    try {
                        achievementCheck.accept(userId);
                    } catch (RuntimeException exception) {
                        notice = Notice.GOAL_CHECK_FAILED;
                    }
                }

                final SettingsService.Data data;

                try {
                    data = settingsService.load(userId);
                } catch (RuntimeException exception) {
                    Notice failureNotice = saved
                            ? Notice.SAVED_REFRESH_FAILED
                            : notice == Notice.NONE
                            ? Notice.LOAD_FAILED
                            : notice;

                    state.postValue(
                            new UiState(
                                    false,
                                    previousData,
                                    failureNotice
                            )
                    );
                    return;
                }

                state.postValue(
                        new UiState(false, data, notice)
                );
            });
        } catch (RejectedExecutionException exception) {
            state.setValue(
                    new UiState(
                            false,
                            previousData,
                            update == null
                                    ? Notice.LOAD_FAILED
                                    : Notice.SAVE_FAILED
                    )
            );
        }
    }

    private Notice noticeFor(SettingsService.Result result) {
        switch (result) {
            case SUCCESS:
                return Notice.NONE;

            case INVALID_GOAL:
                return Notice.INVALID_GOAL;

            case USERNAME_REQUIRED:
                return Notice.USERNAME_REQUIRED;

            case USERNAME_EXISTS:
                return Notice.USERNAME_EXISTS;

            default:
                return Notice.SAVE_FAILED;
        }
    }
}