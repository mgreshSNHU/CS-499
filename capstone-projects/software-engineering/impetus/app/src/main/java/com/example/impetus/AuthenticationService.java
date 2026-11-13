package com.example.impetus;

import java.util.Objects;

/**
 * Applies authentication and registration rules independently
 * of Android screens.
 */
public final class AuthenticationService {

    public enum Status {
        SUCCESS,
        USERNAME_REQUIRED,
        PASSWORD_REQUIRED,
        PASSWORD_TOO_SHORT,
        INVALID_CREDENTIALS,
        USERNAME_EXISTS
    }

    public static final class Result {

        public final Status status;
        public final long userId;

        private Result(Status status, long userId) {
            this.status = status;
            this.userId = userId;
        }
    }

    private final UserRepository userRepository;

    public AuthenticationService(UserRepository userRepository) {
        this.userRepository =
                Objects.requireNonNull(userRepository);
    }

    /**
     * Trims usernames while preserving password characters exactly.
     * The minimum password length applies only to registration.
     */
    public Result authenticate(
            String username,
            String password,
            boolean creatingAccount
    ) {
        String normalizedUsername =
                username == null ? "" : username.trim();

        if (normalizedUsername.isEmpty()) {
            return failure(Status.USERNAME_REQUIRED);
        }

        if (password == null || password.isEmpty()) {
            return failure(Status.PASSWORD_REQUIRED);
        }

        if (creatingAccount && password.length() < 6) {
            return failure(Status.PASSWORD_TOO_SHORT);
        }

        long userId = creatingAccount
                ? userRepository.createUser(
                normalizedUsername,
                password
        )
                : userRepository.authenticateUser(
                normalizedUsername,
                password
        );

        if (userId == -1) {
            return failure(
                    creatingAccount
                            ? Status.USERNAME_EXISTS
                            : Status.INVALID_CREDENTIALS
            );
        }

        if (userId <= 0) {
            throw new IllegalStateException(
                    "Repository returned an invalid user ID."
            );
        }

        return new Result(Status.SUCCESS, userId);
    }

    private Result failure(Status status) {
        return new Result(status, -1);
    }
}