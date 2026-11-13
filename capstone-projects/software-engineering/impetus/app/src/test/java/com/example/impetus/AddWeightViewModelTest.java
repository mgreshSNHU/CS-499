package com.example.impetus;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;

public class AddWeightViewModelTest {

    @Rule
    public final InstantTaskExecutorRule instantTaskExecutorRule =
            new InstantTaskExecutorRule();

    private final FakeWeightRepository repository =
            new FakeWeightRepository();

    private final QueuedExecutor executor = new QueuedExecutor();

    private int achievementChecks;

    @Test
    public void invalidWeightNeverSchedulesASave() {
        AddWeightViewModel viewModel = createViewModel(false);

        viewModel.saveWeighIn(
                1L, false, -1L,
                "0", "Nov 10, 2026", "4:00 PM", 5, ""
        );

        assertEquals(
                AddWeightViewModel.SaveStatus.INVALID_WEIGHT,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(0, executor.tasks.size());
        assertEquals(0, repository.addCalls);
    }

    @Test
    public void repeatedSubmissionSavesOnlyOnce() {
        AddWeightViewModel viewModel = createViewModel(false);

        save(viewModel, false);
        save(viewModel, false);

        assertEquals(
                AddWeightViewModel.SaveStatus.SAVING,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(1, executor.tasks.size());

        executor.runNext();

        assertEquals(
                AddWeightViewModel.SaveStatus.SAVED,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(1, repository.addCalls);
        assertEquals(1, achievementChecks);

        // A completed operation must not save again.
        save(viewModel, false);

        assertEquals(0, executor.tasks.size());
        assertEquals(1, repository.addCalls);
    }

    @Test
    public void failedInsertCanBeRetriedWithoutCheckingAchievement() {
        AddWeightViewModel viewModel = createViewModel(false);
        repository.failWrites = true;

        save(viewModel, false);
        executor.runNext();

        assertEquals(
                AddWeightViewModel.SaveStatus.SAVE_FAILED,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(0, achievementChecks);

        repository.failWrites = false;

        save(viewModel, false);
        executor.runNext();

        assertEquals(
                AddWeightViewModel.SaveStatus.SAVED,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(2, repository.addCalls);
        assertEquals(1, achievementChecks);
    }

    @Test
    public void databaseExceptionProducesSaveFailure() {
        AddWeightViewModel viewModel = createViewModel(false);
        repository.throwOnWrite = true;

        save(viewModel, false);
        executor.runNext();

        assertEquals(
                AddWeightViewModel.SaveStatus.SAVE_FAILED,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(0, achievementChecks);
    }

    @Test
    public void achievementFailureDoesNotTurnSuccessfulSaveIntoRetry() {
        AddWeightViewModel viewModel = createViewModel(true);

        save(viewModel, false);
        executor.runNext();

        assertEquals(
                AddWeightViewModel.SaveStatus
                        .SAVED_WITH_NOTIFICATION_WARNING,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(1, repository.addCalls);

        save(viewModel, false);

        assertEquals(0, executor.tasks.size());
        assertEquals(1, repository.addCalls);
    }

    @Test
    public void editUpdatesExistingEntryInsteadOfInserting() {
        AddWeightViewModel viewModel = createViewModel(false);

        save(viewModel, true);
        executor.runNext();

        assertEquals(
                AddWeightViewModel.SaveStatus.SAVED,
                viewModel.getSaveStatus().getValue()
        );
        assertEquals(0, repository.addCalls);
        assertEquals(1, repository.updateCalls);
        assertEquals(1, achievementChecks);
    }

    private AddWeightViewModel createViewModel(
            boolean failAchievementCheck
    ) {
        return new AddWeightViewModel(
                new WeightManagementService(repository),
                userId -> {
                    achievementChecks++;

                    if (failAchievementCheck) {
                        throw new IllegalStateException(
                                "Simulated achievement failure"
                        );
                    }
                },
                executor
        );
    }

    private void save(
            AddWeightViewModel viewModel,
            boolean editMode
    ) {
        viewModel.saveWeighIn(
                1L,
                editMode,
                editMode ? 42L : -1L,
                "210",
                "Nov 10, 2026",
                "4:00 PM",
                5,
                ""
        );
    }

    /**
     * Holds work until the test explicitly runs it.
     */
    private static class QueuedExecutor implements Executor {

        final Queue<Runnable> tasks = new ArrayDeque<>();

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        void runNext() {
            tasks.remove().run();
        }
    }

    private static class FakeWeightRepository
            implements WeightRepository {

        int addCalls;
        int updateCalls;

        boolean failWrites;
        boolean throwOnWrite;

        @Override
        public long addWeighIn(
                long userId,
                double weight,
                String date,
                String time,
                int mood,
                String notes
        ) {
            addCalls++;
            checkForException();

            return failWrites ? -1L : 42L;
        }

        @Override
        public boolean updateWeighIn(
                long weighInId,
                long userId,
                double weight,
                String date,
                String time,
                int mood,
                String notes
        ) {
            updateCalls++;
            checkForException();

            return !failWrites;
        }

        @Override
        public List<WeighInEntry> getWeighInsForUser(long userId) {
            throw new UnsupportedOperationException(
                    "History is not used by this test fake."
            );
        }

        @Override
        public boolean deleteWeighIn(long weighInId, long userId) {
            throw new UnsupportedOperationException(
                    "Deletion is not used by these tests."
            );
        }

        @Override
        public boolean recordGoalAchievement(
                long userId,
                double expectedGoalWeight
        ) {
            throw new UnsupportedOperationException(
                    "Achievement handling is supplied separately."
            );
        }

        private void checkForException() {
            if (throwOnWrite) {
                throw new IllegalStateException(
                        "Simulated database failure"
                );
            }
        }
    }
}