package com.example.impetus;

import java.util.List;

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