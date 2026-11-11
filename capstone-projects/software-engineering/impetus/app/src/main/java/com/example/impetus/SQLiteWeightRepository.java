package com.example.impetus;

import java.util.List;

/**
 * Implements weigh-in storage using the existing SQLite helper.
 */
public class SQLiteWeightRepository implements WeightRepository {

    private final DatabaseHelper databaseHelper;

    public SQLiteWeightRepository(DatabaseHelper databaseHelper) {
        if (databaseHelper == null) {
            throw new IllegalArgumentException(
                    "Database helper is required."
            );
        }

        this.databaseHelper = databaseHelper;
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
        return databaseHelper.addWeighIn(
                userId, weight, date, time, mood, notes
        );
    }

    @Override
    public List<WeighInEntry> getWeighInsForUser(long userId) {
        return databaseHelper.getWeighInsForUser(userId);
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
        return databaseHelper.updateWeighIn(
                weighInId, userId, weight, date, time, mood, notes
        );
    }

    @Override
    public boolean deleteWeighIn(long weighInId, long userId) {
        return databaseHelper.deleteWeighIn(weighInId, userId);
    }

    @Override
    public boolean recordGoalAchievement(
            long userId,
            double expectedGoalWeight
    ) {
        return databaseHelper.recordGoalAchievement(
                userId,
                expectedGoalWeight
        );
    }
}