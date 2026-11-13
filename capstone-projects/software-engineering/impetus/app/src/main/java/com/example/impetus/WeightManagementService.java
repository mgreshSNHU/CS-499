package com.example.impetus;

import java.util.List;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Coordinates weight validation and weigh-in storage independently
 * of Android screens.
 */
public class WeightManagementService {

    private final WeightRepository weightRepository;

    public WeightManagementService(WeightRepository weightRepository) {
        if (weightRepository == null) {
            throw new IllegalArgumentException(
                    "Weight repository is required."
            );
        }

        this.weightRepository = weightRepository;
    }

    /**
     * Parses and validates a weight entered by the user.
     */
    public double validateWeight(String weightText) {
        if (weightText == null || weightText.trim().isEmpty()) {
            throw new IllegalArgumentException("Weight is required.");
        }

        final double weight;

        try {
            weight = Double.parseDouble(weightText.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Weight must be numeric.",
                    exception
            );
        }

        requireValidWeight(weight);
        return weight;
    }

    /**
     * Validates a weight before creating a weigh-in.
     *
     * @return the inserted row ID, or -1 if insertion fails
     */
    public long addWeighIn(
            long userId,
            double weight,
            String date,
            String time,
            int mood,
            String notes
    ) {
        requireValidWeight(weight);

        return weightRepository.addWeighIn(
                userId, weight, date, time, mood, notes
        );
    }

    /**
     * Validates a weight before updating a user-owned weigh-in.
     */
    public boolean updateWeighIn(
            long weighInId,
            long userId,
            double weight,
            String date,
            String time,
            int mood,
            String notes
    ) {
        requireValidWeight(weight);

        return weightRepository.updateWeighIn(
                weighInId, userId, weight, date, time, mood, notes
        );
    }

    /**
     * Returns pounds remaining for a weight-loss goal.
     * A missing or invalid goal produces zero; the UI decides
     * how to display an unset goal.
     */
    public double calculateRemainingWeight(
            double currentWeight,
            double goalWeight
    ) {
        requireValidWeight(currentWeight);

        if (!hasValidGoal(goalWeight)) {
            return 0.0;
        }

        return Math.max(0.0, currentWeight - goalWeight);
    }

    /**
     * Evaluates whether a weight-loss goal has been reached.
     */
    public boolean isGoalReached(
            double currentWeight,
            double goalWeight
    ) {
        requireValidWeight(currentWeight);

        return hasValidGoal(goalWeight)
                && currentWeight <= goalWeight;
    }

    /**
     * Calculates progress toward a weight-loss goal.
     * The result is restricted to 0 through 100.
     */
    public int calculateProgressPercent(
            double startingWeight,
            double currentWeight,
            double goalWeight
    ) {
        requireValidWeight(startingWeight);
        requireValidWeight(currentWeight);

        if (!hasValidGoal(goalWeight)) {
            return 0;
        }

        if (isGoalReached(currentWeight, goalWeight)) {
            return 100;
        }

        double totalNeeded = startingWeight - goalWeight;

        if (totalNeeded <= 0.0) {
            return 0;
        }

        double lostSoFar = startingWeight - currentWeight;
        double percentage = (lostSoFar / totalNeeded) * 100.0;

        // Clamp before rounding and converting to an integer.
        percentage = Math.max(0.0, Math.min(100.0, percentage));

        return (int) Math.round(percentage);
    }

    private boolean hasValidGoal(double goalWeight) {
        return !Double.isNaN(goalWeight)
                && !Double.isInfinite(goalWeight)
                && goalWeight > 0.0;
    }

    /**
     * Records a new achievement based on the latest recorded weigh-in.
     *
     * @return true only when an achievement is newly recorded
     */
    public boolean recordGoalAchievement(
            long userId,
            double expectedGoalWeight
    ) {
        List<WeighInEntry> entries =
                weightRepository.getWeighInsForUser(userId);

        if (entries.isEmpty()) {
            return false;
        }

        double currentWeight = entries.get(0).getWeight();

        if (!isGoalReached(currentWeight, expectedGoalWeight)) {
            return false;
        }

        return weightRepository.recordGoalAchievement(
                userId,
                expectedGoalWeight
        );
    }

    /**
     * Calculates current weight minus starting weight.
     * A negative result represents weight loss.
     */
    public double calculateTotalChange(
            double startingWeight,
            double currentWeight
    ) {
        requireValidWeight(startingWeight);
        requireValidWeight(currentWeight);

        return currentWeight - startingWeight;
    }

    /**
     * Compares the latest weight with the nearest entry at least
     * seven calendar days earlier. Falls back to the earliest entry.
     */
    public double calculateWeeklyChange(
            List<WeighInEntry> entries,
            Locale locale
    ) {
        List<WeighInEntry> ordered =
                getReadableEntriesNewestFirst(entries, locale);

        if (ordered.size() < 2) {
            return 0.0;
        }

        WeighInEntry latest = ordered.get(0);

        LocalDate latestDate =
                WeighInChronology.parseTimestamp(latest, locale)
                        .toLocalDate();

        WeighInEntry comparison = ordered.get(ordered.size() - 1);

        for (int index = 1; index < ordered.size(); index++) {
            WeighInEntry candidate = ordered.get(index);

            LocalDate candidateDate =
                    WeighInChronology.parseTimestamp(candidate, locale)
                            .toLocalDate();

            if (ChronoUnit.DAYS.between(candidateDate, latestDate) >= 7) {
                comparison = candidate;
                break;
            }
        }

        return calculateTotalChange(
                comparison.getWeight(),
                latest.getWeight()
        );
    }

    /**
     * Counts distinct consecutive calendar days ending on the
     * latest readable recorded day.
     */
    public int calculateTrackingStreak(
            List<WeighInEntry> entries,
            Locale locale
    ) {
        List<WeighInEntry> ordered =
                getReadableEntriesNewestFirst(entries, locale);

        if (ordered.isEmpty()) {
            return 0;
        }

        Set<LocalDate> recordedDays = new HashSet<>();

        for (WeighInEntry entry : ordered) {
            recordedDays.add(
                    WeighInChronology.parseTimestamp(entry, locale)
                            .toLocalDate()
            );
        }

        LocalDate day =
                WeighInChronology.parseTimestamp(ordered.get(0), locale)
                        .toLocalDate();

        int streak = 0;

        while (recordedDays.contains(day)) {
            streak++;
            day = day.minusDays(1);
        }

        return streak;
    }

    /**
     * Returns user-owned weigh-ins in the repository's newest-first order.
     */
    public List<WeighInEntry> getWeighInsForUser(long userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "A valid user ID is required."
            );
        }

        return weightRepository.getWeighInsForUser(userId);
    }

    /**
     * Deletes a weigh-in only within the specified user's records.
     */
    public boolean deleteWeighIn(long weighInId, long userId) {
        if (weighInId <= 0 || userId <= 0) {
            return false;
        }

        return weightRepository.deleteWeighIn(weighInId, userId);
    }

    /**
     * Excludes unreadable timestamps from date-based statistics.
     * The original records remain stored and available for correction.
     */
    private List<WeighInEntry> getReadableEntriesNewestFirst(
            List<WeighInEntry> entries,
            Locale locale
    ) {
        List<WeighInEntry> readable = new ArrayList<>();

        for (WeighInEntry entry : entries) {
            if (WeighInChronology.parseTimestamp(entry, locale) != null) {
                readable.add(entry);
            }
        }

        return WeighInChronology.newestFirst(readable, locale);
    }

    private void requireValidWeight(double weight) {
        if (Double.isNaN(weight)
                || Double.isInfinite(weight)
                || weight <= 0) {
            throw new IllegalArgumentException(
                    "Weight must be a finite, positive number."
            );
        }
    }
}