package com.example.impetus;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class DashboardViewModelTest {

    @Rule
    public final InstantTaskExecutorRule instantTaskExecutorRule =
            new InstantTaskExecutorRule();

    private final FakeWeightRepository repository =
            new FakeWeightRepository();

    private final QueuedExecutor executor = new QueuedExecutor();

    private final UserRepository userRepository =
            new UserRepository() {
                @Override
                public String getUsername(long userId) {
                    return "Michael";
                }

                @Override
                public double getGoalWeight(long userId) {
                    return 200.0;
                }

                @Override
                public long createUser(String username, String password) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public long authenticateUser(String username, String password) {
                    throw new UnsupportedOperationException();
                }
            };

    @Test
    public void loadsSummaryAndLimitsRecentEntriesToThree() {
        addFourEntries();

        DashboardViewModel viewModel = createViewModel();

        viewModel.refresh();
        executor.runNext();

        DashboardViewModel.UiState state =
                viewModel.getState().getValue();

        assertFalse(state.busy);
        assertEquals(DashboardViewModel.Error.NONE, state.error);

        assertEquals("Michael", state.data.username);
        assertEquals(4, state.data.entries.size());
        assertEquals(3, state.data.recentEntries.size());
        assertEquals(4L, state.data.currentEntry.getId());

        assertEquals(20.0, state.data.remainingWeight, 0.0001);
        assertEquals(60, state.data.progressPercent);
        assertEquals(-30.0, state.data.weeklyChange, 0.0001);
        assertEquals(4, state.data.trackingStreak);
        assertFalse(state.data.goalReached);

        assertEquals(7L, repository.lastReadUserId);
    }

    @Test
    public void deletionReloadsPreviouslyHiddenEntry() {
        addFourEntries();

        DashboardViewModel viewModel = createViewModel();

        viewModel.refresh();
        executor.runNext();

        viewModel.deleteWeighIn(4L);
        executor.runNext();

        DashboardData data =
                viewModel.getState().getValue().data;

        assertEquals(3, data.entries.size());
        assertEquals(3, data.recentEntries.size());

        assertEquals(3L, data.recentEntries.get(0).getId());
        assertEquals(2L, data.recentEntries.get(1).getId());
        assertEquals(1L, data.recentEntries.get(2).getId());

        assertEquals(7L, repository.lastDeleteUserId);
    }

    @Test
    public void failedDeletionKeepsEntryAndReportsError() {
        addFourEntries();

        DashboardViewModel viewModel = createViewModel();

        viewModel.refresh();
        executor.runNext();

        repository.failDeletes = true;

        viewModel.deleteWeighIn(4L);
        executor.runNext();

        DashboardViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(
                DashboardViewModel.Error.DELETE_FAILED,
                state.error
        );

        assertFalse(state.busy);
        assertEquals(4, state.data.entries.size());
        assertEquals(4L, state.data.currentEntry.getId());
    }

    @Test
    public void failedRefreshPreservesPreviousSnapshot() {
        addFourEntries();

        DashboardViewModel viewModel = createViewModel();

        viewModel.refresh();
        executor.runNext();

        DashboardData previous =
                viewModel.getState().getValue().data;

        repository.failReads = true;

        viewModel.refresh();
        executor.runNext();

        DashboardViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(
                DashboardViewModel.Error.LOAD_FAILED,
                state.error
        );

        assertFalse(state.busy);
        assertSame(previous, state.data);
    }

    @Test
    public void emptyHistoryProducesEmptyDashboardData() {
        DashboardViewModel viewModel = createViewModel();

        viewModel.refresh();
        executor.runNext();

        DashboardData data =
                viewModel.getState().getValue().data;

        assertTrue(data.entries.isEmpty());
        assertTrue(data.recentEntries.isEmpty());
        assertNull(data.currentEntry);

        assertEquals(0, data.progressPercent);
        assertEquals(0, data.trackingStreak);
        assertFalse(data.goalReached);
    }

    @Test
    public void pendingLoadPreventsOverlappingRequests() {
        addFourEntries();

        DashboardViewModel viewModel = createViewModel();

        viewModel.refresh();
        viewModel.refresh();
        viewModel.deleteWeighIn(4L);

        assertTrue(viewModel.getState().getValue().busy);
        assertEquals(1, executor.tasks.size());

        executor.runNext();

        assertEquals(1, repository.readCalls);
        assertEquals(0, repository.deleteCalls);
        assertEquals(
                4,
                viewModel.getState().getValue().data.entries.size()
        );
    }

    private DashboardViewModel createViewModel() {
        return new DashboardViewModel(
                new WeightManagementService(repository),
                userRepository,
                executor,
                Locale.US,
                7L
        );
    }

    private void addFourEntries() {
        repository.entries.addAll(
                Arrays.asList(
                        entry(4L, "Nov 10, 2026", 220.0),
                        entry(3L, "Nov 9, 2026", 230.0),
                        entry(2L, "Nov 8, 2026", 240.0),
                        entry(1L, "Nov 7, 2026", 250.0)
                )
        );
    }

    private WeighInEntry entry(
            long id,
            String date,
            double weight
    ) {
        return new WeighInEntry(
                id, date, "12:00 PM", weight, 5, ""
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

    private static class FakeWeightRepository
            implements WeightRepository {

        final List<WeighInEntry> entries = new ArrayList<>();

        boolean failReads;
        boolean failDeletes;

        int readCalls;
        int deleteCalls;

        long lastReadUserId;
        long lastDeleteUserId;

        @Override
        public List<WeighInEntry> getWeighInsForUser(long userId) {
            readCalls++;
            lastReadUserId = userId;

            if (failReads) {
                throw new IllegalStateException(
                        "Simulated read failure"
                );
            }

            return new ArrayList<>(entries);
        }

        @Override
        public boolean deleteWeighIn(long weighInId, long userId) {
            deleteCalls++;
            lastDeleteUserId = userId;

            if (failDeletes) {
                return false;
            }

            return entries.removeIf(
                    entry -> entry.getId() == weighInId
            );
        }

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
        public boolean recordGoalAchievement(
                long userId,
                double expectedGoalWeight
        ) {
            throw new UnsupportedOperationException();
        }
    }
}