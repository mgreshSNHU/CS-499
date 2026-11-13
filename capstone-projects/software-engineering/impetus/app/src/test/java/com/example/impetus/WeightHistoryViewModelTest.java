package com.example.impetus;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;

import org.junit.Rule;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public class WeightHistoryViewModelTest {

    @Rule
    public final InstantTaskExecutorRule instantTaskExecutorRule =
            new InstantTaskExecutorRule();

    private final FakeWeightRepository repository =
            new FakeWeightRepository();

    private final UserRepository userRepository =
            new UserRepository() {
                @Override
                public double getGoalWeight(long userId) {
                    return 245.0;
                }

                @Override
                public String getUsername(long userId) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public long createUser(String username, String password) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public long authenticateUser(
                        String username,
                        String password
                ) {
                    throw new UnsupportedOperationException();
                }
            };

    @Test
    public void preparesNewestFirstHistoryAndOldestFirstChart() {
        addEntries();

        WeightHistoryViewModel viewModel = createViewModel();
        viewModel.refresh();

        WeightHistoryData data =
                viewModel.getState().getValue().data;

        assertEquals(3L, data.entries.get(0).getId());
        assertEquals(1L, data.entries.get(2).getId());

        assertEquals(
                Arrays.asList(250.0, 245.0, 240.0),
                data.chartWeights
        );

        assertEquals(3L, data.currentEntry.getId());
        assertEquals(1L, data.startingEntry.getId());
        assertEquals(-10.0, data.totalChange, 0.0001);
        assertTrue(data.goalReached);
        assertEquals(7L, repository.lastReadUserId);
    }

    @Test
    public void emptyHistoryHasNoEndpointsOrAchievement() {
        WeightHistoryViewModel viewModel = createViewModel();
        viewModel.refresh();

        WeightHistoryData data =
                viewModel.getState().getValue().data;

        assertTrue(data.entries.isEmpty());
        assertTrue(data.chartWeights.isEmpty());
        assertNull(data.currentEntry);
        assertNull(data.startingEntry);
        assertEquals(0.0, data.totalChange, 0.0001);
        assertEquals(245.0, data.goalWeight, 0.0001);
        assertFalse(data.goalReached);
    }

    @Test
    public void deletingLatestEntryRecalculatesProgress() {
        addEntries();

        WeightHistoryViewModel viewModel = createViewModel();
        viewModel.refresh();
        viewModel.deleteWeighIn(3L);

        WeightHistoryData data =
                viewModel.getState().getValue().data;

        assertEquals(2, data.entries.size());
        assertEquals(2L, data.currentEntry.getId());
        assertEquals(-5.0, data.totalChange, 0.0001);
        assertEquals(
                Arrays.asList(250.0, 245.0),
                data.chartWeights
        );
        assertTrue(data.goalReached);
        assertEquals(7L, repository.lastDeleteUserId);
    }

    @Test
    public void failedRefreshPreservesPreviouslyLoadedData() {
        addEntries();

        WeightHistoryViewModel viewModel = createViewModel();
        viewModel.refresh();

        WeightHistoryData previous =
                viewModel.getState().getValue().data;

        repository.failReads = true;
        viewModel.refresh();

        WeightHistoryViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(
                WeightHistoryViewModel.Error.LOAD_FAILED,
                state.error
        );
        assertFalse(state.busy);
        assertSame(previous, state.data);
    }

    @Test
    public void failedDeletionKeepsRecordAndReportsFailure() {
        addEntries();

        WeightHistoryViewModel viewModel = createViewModel();
        viewModel.refresh();

        repository.failDeletes = true;
        viewModel.deleteWeighIn(3L);

        WeightHistoryViewModel.UiState state =
                viewModel.getState().getValue();

        assertEquals(
                WeightHistoryViewModel.Error.DELETE_FAILED,
                state.error
        );
        assertFalse(state.busy);
        assertEquals(3, state.data.entries.size());
        assertEquals(3L, state.data.currentEntry.getId());
    }

    private WeightHistoryViewModel createViewModel() {
        return new WeightHistoryViewModel(
                new WeightManagementService(repository),
                userRepository,
                Runnable::run,
                7L
        );
    }

    private void addEntries() {
        repository.entries.addAll(
                Arrays.asList(
                        entry(3L, "Nov 10, 2026", 240.0),
                        entry(2L, "Nov 9, 2026", 245.0),
                        entry(1L, "Nov 8, 2026", 250.0)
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

    private static class FakeWeightRepository
            implements WeightRepository {

        final List<WeighInEntry> entries = new ArrayList<>();

        boolean failReads;
        boolean failDeletes;

        long lastReadUserId;
        long lastDeleteUserId;

        @Override
        public List<WeighInEntry> getWeighInsForUser(long userId) {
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