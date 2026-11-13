package com.example.impetus;

import androidx.annotation.MainThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * Coordinates history loading, deletion, and progress presentation.
 */
public class WeightHistoryViewModel extends ViewModel {

    public enum Error {
        NONE,
        LOAD_FAILED,
        DELETE_FAILED
    }

    public static final class UiState {

        public final boolean busy;
        public final WeightHistoryData data;
        public final Error error;

        private UiState(
                boolean busy,
                WeightHistoryData data,
                Error error
        ) {
            this.busy = busy;
            this.data = data;
            this.error = error;
        }
    }

    private final WeightManagementService weightManagementService;
    private final UserRepository userRepository;
    private final Executor executor;
    private final long userId;

    private final MutableLiveData<UiState> state =
            new MutableLiveData<>(
                    new UiState(false, null, Error.NONE)
            );

    public WeightHistoryViewModel(
            WeightManagementService weightManagementService,
            UserRepository userRepository,
            Executor executor,
            long userId
    ) {
        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "A valid user ID is required."
            );
        }

        this.weightManagementService =
                Objects.requireNonNull(weightManagementService);

        this.userRepository =
                Objects.requireNonNull(userRepository);

        this.executor = Objects.requireNonNull(executor);
        this.userId = userId;
    }

    public LiveData<UiState> getState() {
        return state;
    }

    @MainThread
    public void refresh() {
        runOperation(null);
    }

    @MainThread
    public void deleteWeighIn(long weighInId) {
        if (weighInId > 0) {
            runOperation(weighInId);
        }
    }

    @MainThread
    public void clearError() {
        UiState current = state.getValue();

        if (current != null && current.error != Error.NONE) {
            state.setValue(
                    new UiState(
                            current.busy,
                            current.data,
                            Error.NONE
                    )
            );
        }
    }

    @MainThread
    private void runOperation(Long weighInIdToDelete) {
        UiState current = state.getValue();

        if (current != null && current.busy) {
            return;
        }

        WeightHistoryData previousData =
                current == null ? null : current.data;

        state.setValue(
                new UiState(true, previousData, Error.NONE)
        );

        try {
            executor.execute(() -> {
                Error operationError = Error.NONE;

                if (weighInIdToDelete != null) {
                    try {
                        boolean deleted =
                                weightManagementService.deleteWeighIn(
                                        weighInIdToDelete,
                                        userId
                                );

                        if (!deleted) {
                            operationError = Error.DELETE_FAILED;
                        }
                    } catch (RuntimeException exception) {
                        operationError = Error.DELETE_FAILED;
                    }
                }

                try {
                    state.postValue(
                            new UiState(
                                    false,
                                    loadData(),
                                    operationError
                            )
                    );
                } catch (RuntimeException exception) {
                    state.postValue(
                            new UiState(
                                    false,
                                    previousData,
                                    operationError == Error.NONE
                                            ? Error.LOAD_FAILED
                                            : operationError
                            )
                    );
                }
            });
        } catch (RejectedExecutionException exception) {
            state.setValue(
                    new UiState(
                            false,
                            previousData,
                            weighInIdToDelete == null
                                    ? Error.LOAD_FAILED
                                    : Error.DELETE_FAILED
                    )
            );
        }
    }

    private WeightHistoryData loadData() {
        List<WeighInEntry> entries =
                weightManagementService.getWeighInsForUser(userId);

        double goalWeight =
                userRepository.getGoalWeight(userId);

        double totalChange = 0.0;
        boolean goalReached = false;

        if (!entries.isEmpty()) {
            double currentWeight = entries.get(0).getWeight();

            double startingWeight =
                    entries.get(entries.size() - 1).getWeight();

            totalChange =
                    weightManagementService.calculateTotalChange(
                            startingWeight,
                            currentWeight
                    );

            goalReached =
                    weightManagementService.isGoalReached(
                            currentWeight,
                            goalWeight
                    );
        }

        return new WeightHistoryData(
                entries,
                goalWeight,
                totalChange,
                goalReached
        );
    }
}