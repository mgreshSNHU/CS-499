package com.example.impetus;

import androidx.annotation.MainThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.LongConsumer;

/**
 * Coordinates weigh-in saves and exposes their state to the screen.
 * Dependencies must not retain an Activity or its views.
 */
public class AddWeightViewModel extends ViewModel {

    public enum SaveStatus {
        IDLE,
        SAVING,
        INVALID_WEIGHT,
        SAVE_FAILED,
        SAVED,
        SAVED_WITH_NOTIFICATION_WARNING
    }

    private final WeightManagementService weightManagementService;
    private final LongConsumer achievementCheck;
    private final Executor executor;

    private final MutableLiveData<SaveStatus> saveStatus =
            new MutableLiveData<>(SaveStatus.IDLE);

    public AddWeightViewModel(
            WeightManagementService weightManagementService,
            LongConsumer achievementCheck,
            Executor executor
    ) {
        this.weightManagementService =
                Objects.requireNonNull(weightManagementService);

        this.achievementCheck =
                Objects.requireNonNull(achievementCheck);

        this.executor = Objects.requireNonNull(executor);
    }

    public LiveData<SaveStatus> getSaveStatus() {
        return saveStatus;
    }

    /**
     * Validates input and schedules one save operation.
     * A completed save cannot be submitted again by this ViewModel.
     */
    @MainThread
    public void saveWeighIn(
            long userId,
            boolean editMode,
            long weighInId,
            String weightText,
            String date,
            String time,
            int mood,
            String notes
    ) {
        SaveStatus current = saveStatus.getValue();

        if (current == SaveStatus.SAVING
                || current == SaveStatus.SAVED
                || current == SaveStatus.SAVED_WITH_NOTIFICATION_WARNING) {
            return;
        }

        if (userId <= 0 || (editMode && weighInId <= 0)) {
            saveStatus.setValue(SaveStatus.SAVE_FAILED);
            return;
        }

        final double weight;

        try {
            weight = weightManagementService.validateWeight(weightText);
        } catch (IllegalArgumentException exception) {
            saveStatus.setValue(SaveStatus.INVALID_WEIGHT);
            return;
        }

        saveStatus.setValue(SaveStatus.SAVING);

        try {
            executor.execute(() -> performSave(
                    userId,
                    editMode,
                    weighInId,
                    weight,
                    date,
                    time,
                    mood,
                    notes
            ));
        } catch (RejectedExecutionException exception) {
            saveStatus.setValue(SaveStatus.SAVE_FAILED);
        }
    }

    private void performSave(
            long userId,
            boolean editMode,
            long weighInId,
            double weight,
            String date,
            String time,
            int mood,
            String notes
    ) {
        final boolean saved;

        try {
            if (editMode) {
                saved = weightManagementService.updateWeighIn(
                        weighInId,
                        userId,
                        weight,
                        date,
                        time,
                        mood,
                        notes
                );
            } else {
                saved = weightManagementService.addWeighIn(
                        userId,
                        weight,
                        date,
                        time,
                        mood,
                        notes
                ) != -1;
            }
        } catch (RuntimeException exception) {
            saveStatus.postValue(SaveStatus.SAVE_FAILED);
            return;
        }

        if (!saved) {
            saveStatus.postValue(SaveStatus.SAVE_FAILED);
            return;
        }

        try {
            achievementCheck.accept(userId);
        } catch (RuntimeException exception) {
            // The entry was saved. Do not invite a duplicate save.
            saveStatus.postValue(
                    SaveStatus.SAVED_WITH_NOTIFICATION_WARNING
            );
            return;
        }

        saveStatus.postValue(SaveStatus.SAVED);
    }
}