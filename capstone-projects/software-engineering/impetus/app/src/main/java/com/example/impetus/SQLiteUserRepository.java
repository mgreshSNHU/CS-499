package com.example.impetus;

import java.util.Objects;

import android.database.sqlite.SQLiteConstraintException;

/**
 * Retrieves account information through the existing database helper.
 */
public class SQLiteUserRepository
        implements UserRepository, UserSettingsRepository {

    private final DatabaseHelper databaseHelper;

    public SQLiteUserRepository(DatabaseHelper databaseHelper) {
        this.databaseHelper =
                Objects.requireNonNull(databaseHelper);
    }

    @Override
    public String getUsername(long userId) {
        return databaseHelper.getUsername(userId);
    }

    @Override
    public double getGoalWeight(long userId) {
        return databaseHelper.getGoalWeight(userId);
    }

    @Override
    public long createUser(String username, String password) {
        return databaseHelper.createUser(username, password);
    }

    @Override
    public long authenticateUser(String username, String password) {
        return databaseHelper.authenticateUser(username, password);
    }

    @Override
    public String getPhoneNumber(long userId) {
        return databaseHelper.getPhoneNumber(userId);
    }

    @Override
    public boolean updateGoalWeight(
            long userId,
            double goalWeight
    ) {
        return databaseHelper.updateGoalWeight(userId, goalWeight);
    }

    @Override
    public UserSettingsRepository.ProfileUpdateResult updateProfile(
            long userId,
            String username,
            String phoneNumber
    ) {
        try {
            boolean updated = databaseHelper.updateProfile(
                    userId,
                    username,
                    phoneNumber
            );

            return updated
                    ? UserSettingsRepository.ProfileUpdateResult.UPDATED
                    : UserSettingsRepository.ProfileUpdateResult.UPDATE_FAILED;

        } catch (SQLiteConstraintException exception) {
            return UserSettingsRepository.ProfileUpdateResult.USERNAME_EXISTS;
        }
    }
}