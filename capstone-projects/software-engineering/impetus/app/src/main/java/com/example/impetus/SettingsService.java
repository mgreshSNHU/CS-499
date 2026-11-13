package com.example.impetus;

import java.util.Objects;

/**
 * Applies settings rules independently of Android screens.
 */
public final class SettingsService {

    public enum Result {
        SUCCESS,
        INVALID_GOAL,
        USERNAME_REQUIRED,
        USERNAME_EXISTS,
        UPDATE_FAILED
    }

    public static final class Data {

        public final String username;
        public final String phoneNumber;
        public final double goalWeight;

        public Data(
                String username,
                String phoneNumber,
                double goalWeight
        ) {
            this.username = username;
            this.phoneNumber = phoneNumber;
            this.goalWeight = goalWeight;
        }
    }

    private final UserSettingsRepository userSettingsRepository;
    private final WeightManagementService weightManagementService;

    public SettingsService(
            UserSettingsRepository userSettingsRepository,
            WeightManagementService weightManagementService
    ) {
        this.userSettingsRepository =
                Objects.requireNonNull(userSettingsRepository);

        this.weightManagementService =
                Objects.requireNonNull(weightManagementService);
    }

    public Data load(long userId) {
        return new Data(
                userSettingsRepository.getUsername(userId),
                userSettingsRepository.getPhoneNumber(userId),
                userSettingsRepository.getGoalWeight(userId)
        );
    }

    /**
     * Uses the existing positive, finite weight-validation rule.
     */
    public Result saveGoal(long userId, String goalText) {
        final double goalWeight;

        try {
            goalWeight =
                    weightManagementService.validateWeight(goalText);
        } catch (IllegalArgumentException exception) {
            return Result.INVALID_GOAL;
        }

        boolean updated =
                userSettingsRepository.updateGoalWeight(
                        userId,
                        goalWeight
                );

        return updated ? Result.SUCCESS : Result.UPDATE_FAILED;
    }

    /**
     * Preserves optional phone numbers and trims profile input.
     */
    public Result saveProfile(
            long userId,
            String username,
            String phoneNumber
    ) {
        String normalizedUsername =
                username == null ? "" : username.trim();

        String normalizedPhone =
                phoneNumber == null ? "" : phoneNumber.trim();

        if (normalizedUsername.isEmpty()) {
            return Result.USERNAME_REQUIRED;
        }

        UserSettingsRepository.ProfileUpdateResult result =
                userSettingsRepository.updateProfile(
                        userId,
                        normalizedUsername,
                        normalizedPhone
                );

        switch (result) {
            case UPDATED:
                return Result.SUCCESS;

            case USERNAME_EXISTS:
                return Result.USERNAME_EXISTS;

            default:
                return Result.UPDATE_FAILED;
        }
    }
}