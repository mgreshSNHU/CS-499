package com.example.impetus;

import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Arrays;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.Assert.assertFalse;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

/**
 * Verifies weight validation without Android or database dependencies.
 */
public class WeightManagementServiceTest {

    @Test
    public void calculatesRemainingWeightWithoutGoingNegative() {
        assertEquals(
                65.0,
                service.calculateRemainingWeight(265.0, 200.0),
                0.0001
        );

        assertEquals(
                0.0,
                service.calculateRemainingWeight(195.0, 200.0),
                0.0001
        );
    }

    @Test
    public void calculatesProgressAndClampsItToValidRange() {
        assertEquals(
                50,
                service.calculateProgressPercent(260.0, 230.0, 200.0)
        );

        assertEquals(
                0,
                service.calculateProgressPercent(260.0, 270.0, 200.0)
        );

        assertEquals(
                100,
                service.calculateProgressPercent(260.0, 190.0, 200.0)
        );
    }

    @Test
    public void goalIsReachedAtOrBelowTarget() {
        assertFalse(service.isGoalReached(201.0, 200.0));

        org.junit.Assert.assertTrue(
                service.isGoalReached(200.0, 200.0)
        );

        org.junit.Assert.assertTrue(
                service.isGoalReached(195.0, 200.0)
        );
    }

    @Test
    public void missingOrInvalidGoalProducesNoProgressOrAchievement() {
        double[] invalidGoals = {
                0.0,
                -1.0,
                Double.NaN,
                Double.POSITIVE_INFINITY
        };

        for (double goal : invalidGoals) {
            assertEquals(
                    0,
                    service.calculateProgressPercent(260.0, 230.0, goal)
            );

            assertFalse(service.isGoalReached(230.0, goal));
        }
    }

    @Test
    public void startingAtGoalCountsAsComplete() {
        assertEquals(
                100,
                service.calculateProgressPercent(200.0, 200.0, 200.0)
        );
    }

    @Test
    public void totalChangeDistinguishesLossAndGain() {
        assertEquals(
                -10.0,
                service.calculateTotalChange(250.0, 240.0),
                0.0001
        );

        assertEquals(
                5.0,
                service.calculateTotalChange(250.0, 255.0),
                0.0001
        );
    }

    @Test
    public void emptyAndSingleEntryHistoriesHaveNoWeeklyChange() {
        assertEquals(
                0.0,
                service.calculateWeeklyChange(
                        Collections.emptyList(),
                        Locale.US
                ),
                0.0001
        );

        assertEquals(
                0.0,
                service.calculateWeeklyChange(
                        Collections.singletonList(
                                statisticsEntry(
                                        1L, "Nov 10, 2026", 240.0
                                )
                        ),
                        Locale.US
                ),
                0.0001
        );

        assertEquals(
                0,
                service.calculateTrackingStreak(
                        Collections.emptyList(),
                        Locale.US
                )
        );
    }

    @Test
    public void weeklyChangeUsesNearestEntryAtLeastSevenDaysEarlier() {
        assertEquals(
                -5.0,
                service.calculateWeeklyChange(
                        Arrays.asList(
                                statisticsEntry(4L, "Nov 1, 2026", 250.0),
                                statisticsEntry(2L, "Nov 9, 2026", 241.0),
                                statisticsEntry(3L, "Nov 3, 2026", 245.0),
                                statisticsEntry(1L, "Nov 10, 2026", 240.0)
                        ),
                        Locale.US
                ),
                0.0001
        );
    }

    @Test
    public void weeklyChangeFallsBackToEarliestAvailableEntry() {
        assertEquals(
                -3.0,
                service.calculateWeeklyChange(
                        Arrays.asList(
                                statisticsEntry(1L, "Nov 10, 2026", 240.0),
                                statisticsEntry(2L, "Nov 8, 2026", 243.0)
                        ),
                        Locale.US
                ),
                0.0001
        );
    }

    @Test
    public void streakCountsDistinctConsecutiveDaysAndStopsAtGap() {
        assertEquals(
                3,
                service.calculateTrackingStreak(
                        Arrays.asList(
                                statisticsEntry(1L, "Nov 10, 2026", 240.0),
                                statisticsEntry(2L, "Nov 10, 2026", 241.0),
                                statisticsEntry(3L, "Nov 9, 2026", 242.0),
                                statisticsEntry(4L, "Nov 8, 2026", 243.0),
                                statisticsEntry(5L, "Nov 6, 2026", 245.0)
                        ),
                        Locale.US
                )
        );
    }

    @Test
    public void weeklyChangeUsesCalendarDaysAcrossDaylightSaving() {
        TimeZone originalTimeZone = TimeZone.getDefault();

        try {
            TimeZone.setDefault(
                    TimeZone.getTimeZone("America/New_York")
            );

            assertEquals(
                    -5.0,
                    service.calculateWeeklyChange(
                            Arrays.asList(
                                    statisticsEntry(
                                            1L, "Mar 15, 2026", 240.0
                                    ),
                                    statisticsEntry(
                                            2L, "Mar 8, 2026", 245.0
                                    ),
                                    statisticsEntry(
                                            3L, "Mar 1, 2026", 250.0
                                    )
                            ),
                            Locale.US
                    ),
                    0.0001
            );
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }

    @Test
    public void unreadableTimestampsAreExcludedFromDateStatistics() {
        java.util.List<WeighInEntry> entries = Arrays.asList(
                statisticsEntry(1L, "Nov 10, 2026", 240.0),
                statisticsEntry(2L, "invalid date", 300.0)
        );

        assertEquals(
                0.0,
                service.calculateWeeklyChange(entries, Locale.US),
                0.0001
        );

        assertEquals(
                1,
                service.calculateTrackingStreak(entries, Locale.US)
        );

        // Calculations must not remove records from the supplied list.
        assertEquals(2, entries.size());
    }

    private WeighInEntry statisticsEntry(
            long id,
            String date,
            double weight
    ) {
        return new WeighInEntry(
                id, date, "12:00 PM", weight, 5, ""
        );
    }

    private final FakeWeightRepository repository =
            new FakeWeightRepository();

    private final WeightManagementService service =
            new WeightManagementService(repository);

    @Test
    public void validWeightReturnsInsertedId() {
        long result = service.addWeighIn(
                1L, 264.5, "Nov 10, 2026", "4:00 PM", 5, ""
        );

        assertEquals(42L, result);
    }

    @Test
    public void invalidWeightNeverReachesInsert() {
        try {
            service.addWeighIn(
                    1L, 0.0, "Nov 10, 2026", "4:00 PM", 5, ""
            );
            fail("Expected zero weight to be rejected.");
        } catch (IllegalArgumentException expected) {
            assertFalse(repository.addCalled);
        }
    }

    @Test
    public void invalidWeightNeverReachesUpdate() {
        try {
            service.updateWeighIn(
                    42L, 1L, -10.0,
                    "Nov 10, 2026", "4:00 PM", 5, ""
            );
            fail("Expected negative weight to be rejected.");
        } catch (IllegalArgumentException expected) {
            assertFalse(repository.updateCalled);
        }
    }

    @Test
    public void acceptsPositiveWholeNumber() {
        assertEquals(265.0, service.validateWeight("265"), 0.0001);
    }

    @Test
    public void acceptsPositiveDecimal() {
        assertEquals(264.5, service.validateWeight("264.5"), 0.0001);
    }

    @Test
    public void acceptsSurroundingWhitespace() {
        assertEquals(264.5, service.validateWeight(" 264.5 "), 0.0001);
    }

    @Test
    public void rejectsMissingInput() {
        assertInvalidWeight(null);
        assertInvalidWeight("");
        assertInvalidWeight("   ");
    }

    @Test
    public void rejectsNonnumericInput() {
        assertInvalidWeight("abc");
        assertInvalidWeight("265 lb");
    }

    @Test
    public void rejectsZeroAndNegativeWeights() {
        assertInvalidWeight("0");
        assertInvalidWeight("-0.0");
        assertInvalidWeight("-10");
    }

    @Test
    public void rejectsNonfiniteWeights() {
        assertInvalidWeight("NaN");
        assertInvalidWeight("Infinity");
        assertInvalidWeight("-Infinity");
        assertInvalidWeight("1e309");
    }

    @Test
    public void recordsAchievementOnlyOnce() {
        repository.entries = Collections.singletonList(
                new WeighInEntry(
                        1L, "Nov 10, 2026", "4:00 PM",
                        200.0, 5, ""
                )
        );

        org.junit.Assert.assertTrue(
                service.recordGoalAchievement(1L, 200.0)
        );

        assertFalse(service.recordGoalAchievement(1L, 200.0));
    }

    @Test
    public void olderBelowGoalEntryDoesNotOverrideLatestWeight() {
        // Repository results are ordered newest first.
        repository.entries = java.util.Arrays.asList(
                new WeighInEntry(
                        2L, "Nov 10, 2026", "4:00 PM",
                        210.0, 5, ""
                ),
                new WeighInEntry(
                        3L, "Nov 1, 2026", "4:00 PM",
                        195.0, 5, ""
                )
        );

        assertFalse(service.recordGoalAchievement(1L, 200.0));
        assertFalse(repository.achievementRecorded);
    }

    @Test
    public void noEntriesProducesNoAchievement() {
        assertFalse(service.recordGoalAchievement(1L, 200.0));
        assertFalse(repository.achievementRecorded);
    }

    private void assertInvalidWeight(String input) {
        try {
            service.validateWeight(input);
        } catch (IllegalArgumentException expected) {
            return;
        }

        fail("Expected invalid weight to be rejected: " + input);
    }

    /**
     * Records calls without accessing Android or SQLite.
     */
    private static class FakeWeightRepository implements WeightRepository {

        List<WeighInEntry> entries = Collections.emptyList();
        boolean achievementRecorded;

        boolean addCalled;
        boolean updateCalled;

        @Override
        public long addWeighIn(
                long userId,
                double weight,
                String date,
                String time,
                int mood,
                String notes
        ) {
            addCalled = true;
            return 42L;
        }

        @Override
        public List<WeighInEntry> getWeighInsForUser(long userId) {
            return entries;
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
            updateCalled = true;
            return true;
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
            if (achievementRecorded) {
                return false;
            }

            achievementRecorded = true;
            return true;
        }
    }
}