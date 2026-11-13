package com.example.impetus;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class SettingsFlowTest {

    @Rule
    public final InstantTaskExecutorRule instantTaskExecutorRule =
            new InstantTaskExecutorRule();

    private final FakeSettingsRepository repository =
            new FakeSettingsRepository();

    private final SettingsService service = new SettingsService(
            repository,
            new WeightManagementService(new UnusedWeightRepository())
    );

    private final QueuedExecutor executor = new QueuedExecutor();

    private int achievementChecks;

    @Test
    public void invalidInputDoesNotWriteSettings() {
        assertEquals(
                SettingsService.Result.INVALID_GOAL,
                service.saveGoal(7L, "0")
        );

        assertEquals(
                SettingsService.Result.INVALID_GOAL,
                service.saveGoal(7L, "NaN")
        );

        assertEquals(
                SettingsService.Result.USERNAME_REQUIRED,
                service.saveProfile(7L, "   ", "5550100")
        );

        assertEquals(0, repository.goalWrites);
        assertEquals(0, repository.profileWrites);
    }

    @Test
    public void profileInputIsTrimmedAndDuplicateResultIsReported() {
        assertEquals(
                SettingsService.Result.SUCCESS,
                service.saveProfile(
                        7L, "  Michael Gresh  ", " 5550100 "
                )
        );

        assertEquals("Michael Gresh", repository.username);
        assertEquals("5550100", repository.phoneNumber);

        repository.rejectProfile = true;

        assertEquals(
                SettingsService.Result.USERNAME_EXISTS,
                service.saveProfile(7L, "Existing user", "5550200")
        );
    }

    @Test
    public void goalSaveChecksAchievementAndIgnoresOverlappingRequest() {
        SettingsViewModel viewModel = createViewModel(false);

        viewModel.saveGoal("210");
        viewModel.saveGoal("220");

        assertEquals(1, executor.tasks.size());

        executor.runNext();

        SettingsViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(SettingsViewModel.Notice.NONE, state.notice);
        assertEquals(210.0, state.data.goalWeight, 0.0001);
        assertEquals(1, repository.goalWrites);
        assertEquals(1, achievementChecks);
    }

    @Test
    public void failedGoalSaveDoesNotCheckAchievement() {
        SettingsViewModel viewModel = createViewModel(false);
        repository.failGoalWrites = true;

        viewModel.saveGoal("210");
        executor.runNext();

        assertEquals(
                SettingsViewModel.Notice.SAVE_FAILED,
                viewModel.getState().getValue().notice
        );

        assertEquals(200.0, repository.goalWeight, 0.0001);
        assertEquals(0, achievementChecks);
    }

    @Test
    public void achievementFailureDoesNotReportGoalSaveAsFailed() {
        SettingsViewModel viewModel = createViewModel(true);

        viewModel.saveGoal("210");
        executor.runNext();

        SettingsViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(
                SettingsViewModel.Notice.GOAL_CHECK_FAILED,
                state.notice
        );

        assertEquals(210.0, repository.goalWeight, 0.0001);
        assertEquals(210.0, state.data.goalWeight, 0.0001);
        assertEquals(1, repository.goalWrites);
    }

    @Test
    public void successfulSaveWithFailedReloadPreservesPreviousDisplay() {
        SettingsViewModel viewModel = createViewModel(false);

        viewModel.refresh();
        executor.runNext();

        SettingsService.Data previous =
                viewModel.getState().getValue().data;

        repository.failReads = true;

        viewModel.saveGoal("210");
        executor.runNext();

        SettingsViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(
                SettingsViewModel.Notice.SAVED_REFRESH_FAILED,
                state.notice
        );

        assertEquals(210.0, repository.goalWeight, 0.0001);
        assertSame(previous, state.data);
        assertEquals(1, achievementChecks);
    }

    private SettingsViewModel createViewModel(
            boolean failAchievementCheck
    ) {
        return new SettingsViewModel(
                service,
                userId -> {
                    achievementChecks++;

                    if (failAchievementCheck) {
                        throw new IllegalStateException(
                                "Simulated achievement failure"
                        );
                    }
                },
                executor,
                7L
        );
    }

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

    private static class FakeSettingsRepository
            implements UserSettingsRepository {

        String username = "Michael";
        String phoneNumber = "";
        double goalWeight = 200.0;

        int goalWrites;
        int profileWrites;

        boolean failGoalWrites;
        boolean rejectProfile;
        boolean failReads;

        @Override
        public String getUsername(long userId) {
            checkRead();
            return username;
        }

        @Override
        public String getPhoneNumber(long userId) {
            checkRead();
            return phoneNumber;
        }

        @Override
        public double getGoalWeight(long userId) {
            checkRead();
            return goalWeight;
        }

        @Override
        public boolean updateGoalWeight(long userId, double goalWeight) {
            goalWrites++;

            if (failGoalWrites) {
                return false;
            }

            this.goalWeight = goalWeight;
            return true;
        }

        @Override
        public ProfileUpdateResult updateProfile(
                long userId,
                String username,
                String phoneNumber
        ) {
            profileWrites++;

            if (rejectProfile) {
                return ProfileUpdateResult.USERNAME_EXISTS;
            }

            this.username = username;
            this.phoneNumber = phoneNumber;

            return ProfileUpdateResult.UPDATED;
        }

        private void checkRead() {
            if (failReads) {
                throw new IllegalStateException(
                        "Simulated read failure"
                );
            }
        }
    }

    /**
     * Settings uses only the weight service's validation method here.
     * Unexpected weight-storage calls should fail the test.
     */
    private static class UnusedWeightRepository
            implements WeightRepository {

        @Override
        public long addWeighIn(
                long userId,
                double weight,
                String date,
                String time,
                int mood,
                String notes
        ) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<WeighInEntry> getWeighInsForUser(long userId) {
            throw new UnsupportedOperationException();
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
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean deleteWeighIn(long weighInId, long userId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean recordGoalAchievement(
                long userId,
                double expectedGoalWeight
        ) {
            throw new UnsupportedOperationException();
        }
    }
}