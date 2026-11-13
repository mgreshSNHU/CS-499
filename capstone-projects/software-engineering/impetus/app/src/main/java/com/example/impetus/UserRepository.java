package com.example.impetus;

/**
 * Provides account information independently of SQLite.
 */
public interface UserRepository {

    String getUsername(long userId);

    double getGoalWeight(long userId);
}