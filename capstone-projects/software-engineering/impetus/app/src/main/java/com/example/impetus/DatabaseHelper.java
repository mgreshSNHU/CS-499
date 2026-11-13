package com.example.impetus;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;

import java.util.Locale;
import java.util.ArrayList;

/**
 * Manages the local SQLite database.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    // Database configuration
    private static final String DATABASE_NAME = "impetus.db";
    private static final int DATABASE_VERSION = 3;

    private final PasswordHasher passwordHasher = new PasswordHasher();

    // Users table
    public static final String TABLE_USERS = "users";
    public static final String USER_ID = "id";
    public static final String USERNAME = "username";
    public static final String PASSWORD = "password";
    public static final String GOAL_WEIGHT = "goal_weight";
    public static final String PHONE_NUMBER = "phone_number";
    public static final String GOAL_ACHIEVED = "goal_achieved";

    // Weigh-ins table
    public static final String TABLE_WEIGH_INS = "weigh_ins";
    public static final String WEIGH_IN_ID = "id";
    public static final String WEIGH_IN_USER_ID = "user_id";
    public static final String WEIGHT = "weight";
    public static final String DATE = "date";
    public static final String TIME = "time";
    public static final String MOOD = "mood";
    public static final String NOTES = "notes";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    /**
     * Creates the database tables the first time the database is opened.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        String createUsersTable =
                "CREATE TABLE " + TABLE_USERS + " (" +
                        USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        USERNAME + " TEXT NOT NULL UNIQUE, " +
                        PASSWORD + " TEXT NOT NULL, " +
                        GOAL_WEIGHT + " REAL, " +
                        PHONE_NUMBER + " TEXT, " +
                        GOAL_ACHIEVED + " INTEGER NOT NULL DEFAULT 0" +
                        ")";

        String createWeighInsTable =
                "CREATE TABLE " + TABLE_WEIGH_INS + " (" +
                        WEIGH_IN_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        WEIGH_IN_USER_ID + " INTEGER NOT NULL, " +
                        WEIGHT + " REAL NOT NULL, " +
                        DATE + " TEXT NOT NULL, " +
                        TIME + " TEXT NOT NULL, " +
                        MOOD + " INTEGER, " +
                        NOTES + " TEXT, " +
                        "FOREIGN KEY(" + WEIGH_IN_USER_ID + ") REFERENCES " +
                        TABLE_USERS + "(" + USER_ID + ")" +
                        ")";

        db.execSQL(createUsersTable);
        db.execSQL(createWeighInsTable);
    }

    /**
     * Applies incremental upgrades while preserving existing records.
     */
    @Override
    public void onUpgrade(
            SQLiteDatabase db,
            int oldVersion,
            int newVersion
    ) {
        if (oldVersion < 2 && newVersion >= 2) {
            db.execSQL(
                    "ALTER TABLE " + TABLE_USERS
                            + " ADD COLUMN " + GOAL_ACHIEVED
                            + " INTEGER NOT NULL DEFAULT 0"
            );
        }

        if (oldVersion < 3 && newVersion >= 3) {
            migratePlaintextPasswords(db);
        }
    }

    /**
     * Converts version-one and version-two plaintext passwords to hashes.
     * SQLiteOpenHelper runs this upgrade inside its transaction.
     */
    private void migratePlaintextPasswords(SQLiteDatabase db) {
        ArrayList<Long> userIds = new ArrayList<>();
        ArrayList<String> hashedPasswords = new ArrayList<>();

        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{USER_ID, PASSWORD},
                null,
                null,
                null,
                null,
                null
        )) {
            int idColumn = cursor.getColumnIndexOrThrow(USER_ID);
            int passwordColumn = cursor.getColumnIndexOrThrow(PASSWORD);

            while (cursor.moveToNext()) {
                userIds.add(cursor.getLong(idColumn));

                hashedPasswords.add(
                        passwordHasher.hash(
                                cursor.getString(passwordColumn)
                        )
                );
            }
        }

        // Finish reading before updating the table.
        for (int index = 0; index < userIds.size(); index++) {
            ContentValues values = new ContentValues();
            values.put(PASSWORD, hashedPasswords.get(index));

            int updated = db.update(
                    TABLE_USERS,
                    values,
                    USER_ID + " = ?",
                    new String[]{String.valueOf(userIds.get(index))}
            );

            if (updated != 1) {
                throw new IllegalStateException(
                        "Password migration could not update an account."
                );
            }
        }
    }

    // User account methods

    /**
     * Creates a new local user account.
     *
     * @return the new database row ID, or -1 if the insert fails
     */
    public long createUser(
            String username,
            String password
    ) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(USERNAME, username);
        values.put(PASSWORD, passwordHasher.hash(password));

        try {
            return db.insertOrThrow(
                    TABLE_USERS,
                    null,
                    values
            );
        } catch (SQLiteConstraintException exception) {
            return -1;
        }
    }

    /**
     * Verifies a password against the user's stored salted hash.
     *
     * @return the user ID, or -1 if authentication fails
     */
    public long authenticateUser(
            String username,
            String password
    ) {
        if (username == null || password == null) {
            return -1;
        }

        SQLiteDatabase db = getReadableDatabase();

        final long userId;
        final String storedRecord;

        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{USER_ID, PASSWORD},
                USERNAME + " = ?",
                new String[]{username},
                null,
                null,
                null
        )) {
            if (!cursor.moveToFirst()) {
                return -1;
            }

            userId = cursor.getLong(
                    cursor.getColumnIndexOrThrow(USER_ID)
            );

            storedRecord = cursor.getString(
                    cursor.getColumnIndexOrThrow(PASSWORD)
            );
        }

        return passwordHasher.verify(password, storedRecord)
                ? userId
                : -1;
    }

    /**
     * Updates username and phone number together in one statement.
     * Duplicate usernames raise SQLiteConstraintException.
     */
    public boolean updateProfile(
            long userId,
            String username,
            String phoneNumber
    ) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(USERNAME, username);
        values.put(PHONE_NUMBER, phoneNumber);

        int rowsUpdated = db.update(
                TABLE_USERS,
                values,
                USER_ID + " = ?",
                new String[]{String.valueOf(userId)}
        );

        return rowsUpdated == 1;
    }

    /**
     * Returns the username associated with the specified user ID.
     */
    public String getUsername(long userId) {
        SQLiteDatabase db = getReadableDatabase();

        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{USERNAME},
                USER_ID + " = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst()) {
                return cursor.getString(
                        cursor.getColumnIndexOrThrow(USERNAME)
                );
            }
        }

        return "";
    }

    /**
     * Updates the user's username. A duplicate username violates
     * the table's UNIQUE constraint, so the method returns false if that occurs.
     */
    public boolean updateUsername(
            long userId,
            String username
    ) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(USERNAME, username);

        try {
            int rowsUpdated = db.update(
                    TABLE_USERS,
                    values,
                    USER_ID + " = ?",
                    new String[]{String.valueOf(userId)}
            );

            return rowsUpdated > 0;

        } catch (SQLiteConstraintException exception) {
            return false;
        }
    }

    /**
     * Updates the goal, resetting achievement state only when
     * the target changes.
     */
    public boolean updateGoalWeight(
            long userId,
            double goalWeight
    ) {
        SQLiteDatabase db = getWritableDatabase();

        String sql =
                "UPDATE " + TABLE_USERS
                        + " SET " + GOAL_ACHIEVED
                        + " = CASE WHEN " + GOAL_WEIGHT + " = ?"
                        + " THEN " + GOAL_ACHIEVED
                        + " ELSE 0 END, "
                        + GOAL_WEIGHT + " = ?"
                        + " WHERE " + USER_ID + " = ?";

        try (SQLiteStatement statement = db.compileStatement(sql)) {
            statement.bindDouble(1, goalWeight);
            statement.bindDouble(2, goalWeight);
            statement.bindLong(3, userId);

            return statement.executeUpdateDelete() > 0;
        }
    }

    /**
     * Records an achievement only if the specified goal is still
     * current and has not already been recorded.
     *
     * @return true only for the first successful recording
     */
    public boolean recordGoalAchievement(
            long userId,
            double expectedGoalWeight
    ) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(GOAL_ACHIEVED, 1);

        int rowsUpdated = db.update(
                TABLE_USERS,
                values,
                USER_ID + " = ? AND "
                        + GOAL_WEIGHT + " = ? AND "
                        + GOAL_ACHIEVED + " = 0",
                new String[]{
                        String.valueOf(userId),
                        String.valueOf(expectedGoalWeight)
                }
        );

        return rowsUpdated > 0;
    }

    /**
     * Returns the user's target weight.
     *
     * @return the stored goal weight, or 0.0 if no goal has been set
     */
    public double getGoalWeight(long userId) {
        SQLiteDatabase db = getReadableDatabase();

        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{GOAL_WEIGHT},
                USER_ID + " = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                return cursor.getDouble(0);
            }
        }

        return 0.0;
    }

    /**
     * Updates the phone number used for SMS goal notifications.
     */
    public void updatePhoneNumber(
            long userId,
            String phoneNumber
    ) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(PHONE_NUMBER, phoneNumber);

        int rowsUpdated = db.update(
                TABLE_USERS,
                values,
                USER_ID + " = ?",
                new String[]{String.valueOf(userId)}
        );

    }

    /**
     * Returns the user's saved phone number.
     */
    public String getPhoneNumber(long userId) {
        SQLiteDatabase db = getReadableDatabase();

        try (Cursor cursor = db.query(
                TABLE_USERS,
                new String[]{PHONE_NUMBER},
                USER_ID + " = ?",
                new String[]{String.valueOf(userId)},
                null,
                null,
                null
        )) {
            if (cursor.moveToFirst() && !cursor.isNull(0)) {
                return cursor.getString(0);
            }
        }

        return "";
    }

    // Weigh-in CRUD methods

    /**
     * Creates a new weigh-in for the specified user.
     *
     * @return the new database row ID, or -1 if the insert fails
     */
    public long addWeighIn(
            long userId,
            double weight,
            String date,
            String time,
            int mood,
            String notes
    ) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(WEIGH_IN_USER_ID, userId);
        values.put(WEIGHT, weight);
        values.put(DATE, date);
        values.put(TIME, time);
        values.put(MOOD, mood);
        values.put(NOTES, notes);

        return db.insert(
                TABLE_WEIGH_INS,
                null,
                values
        );
    }

    /**
     * Retrieves the user's weigh-ins ordered by recorded date and time,
     * newest first. Unreadable timestamps follow readable timestamps.
     */
    public ArrayList<WeighInEntry> getWeighInsForUser(
            long userId
    ) {
        SQLiteDatabase db = getReadableDatabase();

        ArrayList<WeighInEntry> entries =
                new ArrayList<>();

        String selection =
                WEIGH_IN_USER_ID + " = ?";

        String[] selectionArgs = {
                String.valueOf(userId)
        };

        try (Cursor cursor = db.query(
                TABLE_WEIGH_INS,
                null,
                selection,
                selectionArgs,
                null,
                null,
                WEIGH_IN_ID + " DESC"
        )) {
            while (cursor.moveToNext()) {
                long id = cursor.getLong(
                        cursor.getColumnIndexOrThrow(WEIGH_IN_ID)
                );

                double weight = cursor.getDouble(
                        cursor.getColumnIndexOrThrow(WEIGHT)
                );

                String date = cursor.getString(
                        cursor.getColumnIndexOrThrow(DATE)
                );

                String time = cursor.getString(
                        cursor.getColumnIndexOrThrow(TIME)
                );

                int mood = cursor.getInt(
                        cursor.getColumnIndexOrThrow(MOOD)
                );

                String notes = cursor.getString(
                        cursor.getColumnIndexOrThrow(NOTES)
                );

                entries.add(
                        new WeighInEntry(
                                id,
                                date,
                                time,
                                weight,
                                mood,
                                notes
                        )
                );
            }
        }

        return new ArrayList<>(
                WeighInChronology.newestFirst(
                        entries,
                        Locale.getDefault()
                )
        );
    }

    /**
     * Updates an existing weigh-in.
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
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(WEIGHT, weight);
        values.put(DATE, date);
        values.put(TIME, time);
        values.put(MOOD, mood);
        values.put(NOTES, notes);

        int rowsUpdated = db.update(
                TABLE_WEIGH_INS,
                values,
                WEIGH_IN_ID + " = ? AND "
                        + WEIGH_IN_USER_ID + " = ?",
                new String[]{
                        String.valueOf(weighInId),
                        String.valueOf(userId)
                }
        );

        return rowsUpdated > 0;
    }

    /**
     * Deletes a weigh-in belonging to the specified user.
     */
    public boolean deleteWeighIn(
            long weighInId,
            long userId
    ) {
        SQLiteDatabase db = getWritableDatabase();

        int rowsDeleted = db.delete(
                TABLE_WEIGH_INS,
                WEIGH_IN_ID + " = ? AND "
                        + WEIGH_IN_USER_ID + " = ?",
                new String[]{
                        String.valueOf(weighInId),
                        String.valueOf(userId)
                }
        );

        return rowsDeleted > 0;
    }
}