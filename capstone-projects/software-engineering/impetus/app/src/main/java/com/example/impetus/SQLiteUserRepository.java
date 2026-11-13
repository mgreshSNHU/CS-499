package com.example.impetus;

import java.util.Objects;

/**
 * Retrieves account information through the existing database helper.
 */
public class SQLiteUserRepository implements UserRepository {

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
}