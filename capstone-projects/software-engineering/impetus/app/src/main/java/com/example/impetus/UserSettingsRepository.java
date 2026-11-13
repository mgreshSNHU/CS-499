package com.example.impetus;

/**
 * Provides the account operations needed by Settings.
 */
public interface UserSettingsRepository {

    enum ProfileUpdateResult {
        UPDATED,
        USERNAME_EXISTS,
        UPDATE_FAILED
    }

    String getUsername(long userId);

    String getPhoneNumber(long userId);

    double getGoalWeight(long userId);

    boolean updateGoalWeight(long userId, double goalWeight);

    ProfileUpdateResult updateProfile(
            long userId,
            String username,
            String phoneNumber
    );
}