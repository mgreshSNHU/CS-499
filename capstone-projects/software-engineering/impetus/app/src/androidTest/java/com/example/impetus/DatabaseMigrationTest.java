package com.example.impetus;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class DatabaseMigrationTest {

    private SQLiteDatabase database;
    private DatabaseHelper helper;

    @Before
    public void setUp() {
        database = SQLiteDatabase.create(null);

        helper = new DatabaseHelper(
                InstrumentationRegistry.getInstrumentation()
                        .getTargetContext()
        );
    }

    @After
    public void tearDown() {
        database.close();
        helper.close();
    }

    @Test
    public void upgradePreservesAccountGoalAndWeighIn() {
        createVersionOneTables();

        database.execSQL(
                "INSERT INTO users "
                        + "(id, username, password, goal_weight, phone_number) "
                        + "VALUES (?, ?, ?, ?, ?)",
                new Object[]{
                        1L, "migration-test", "test-only-password",
                        200.0, "5550100"
                }
        );

        database.execSQL(
                "INSERT INTO weigh_ins "
                        + "(id, user_id, weight, date, time, mood, notes) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{
                        10L, 1L, 265.0, "Nov 10, 2026",
                        "4:00 PM", 5, "Preserve this entry"
                }
        );

        helper.onUpgrade(database, 1, 2);

        try (Cursor cursor = database.rawQuery(
                "SELECT username, password, goal_weight, "
                        + "phone_number, goal_achieved "
                        + "FROM users WHERE id = 1",
                null
        )) {
            assertTrue(cursor.moveToFirst());
            assertEquals("migration-test", cursor.getString(0));
            assertEquals("test-only-password", cursor.getString(1));
            assertEquals(200.0, cursor.getDouble(2), 0.0001);
            assertEquals("5550100", cursor.getString(3));
            assertEquals(0, cursor.getInt(4));
            assertEquals(1, cursor.getCount());
        }

        try (Cursor cursor = database.rawQuery(
                "SELECT user_id, weight, date, time, mood, notes "
                        + "FROM weigh_ins WHERE id = 10",
                null
        )) {
            assertTrue(cursor.moveToFirst());
            assertEquals(1L, cursor.getLong(0));
            assertEquals(265.0, cursor.getDouble(1), 0.0001);
            assertEquals("Nov 10, 2026", cursor.getString(2));
            assertEquals("4:00 PM", cursor.getString(3));
            assertEquals(5, cursor.getInt(4));
            assertEquals("Preserve this entry", cursor.getString(5));
        }
    }

    @Test
    public void freshDatabaseDefaultsAchievementToNotRecorded() {
        helper.onCreate(database);

        database.execSQL(
                "INSERT INTO users (username, password) VALUES (?, ?)",
                new Object[]{"new-test-user", "test-only-password"}
        );

        try (Cursor cursor = database.rawQuery(
                "SELECT goal_achieved FROM users",
                null
        )) {
            assertTrue(cursor.moveToFirst());
            assertEquals(0, cursor.getInt(0));
        }
    }

    @Test
    public void upgradeToVersionThreeHashesPasswordAndPreservesData() {
        createVersionOneTables();

        database.execSQL(
                "INSERT INTO users "
                        + "(id, username, password, goal_weight) "
                        + "VALUES (?, ?, ?, ?)",
                new Object[]{
                        7L, "legacy-user", "Legacy-password-123!", 200.0
                }
        );

        database.execSQL(
                "INSERT INTO weigh_ins "
                        + "(id, user_id, weight, date, time, mood, notes) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                new Object[]{
                        12L, 7L, 265.0, "Nov 10, 2026",
                        "4:00 PM", 5, "Keep this record"
                }
        );

        database.beginTransaction();

        try {
            helper.onUpgrade(database, 1, 3);
            database.setTransactionSuccessful();
        } finally {
            database.endTransaction();
        }

        try (Cursor cursor = database.rawQuery(
                "SELECT id, username, password, goal_weight, goal_achieved "
                        + "FROM users WHERE id = 7",
                null
        )) {
            assertTrue(cursor.moveToFirst());

            String storedRecord = cursor.getString(2);

            assertEquals(7L, cursor.getLong(0));
            assertEquals("legacy-user", cursor.getString(1));
            assertTrue(storedRecord.startsWith("pbkdf2-sha256$"));

            assertTrue(
                    new PasswordHasher().verify(
                            "Legacy-password-123!",
                            storedRecord
                    )
            );

            org.junit.Assert.assertFalse(
                    new PasswordHasher().verify(
                            "Wrong-password",
                            storedRecord
                    )
            );

            assertEquals(200.0, cursor.getDouble(3), 0.0001);
            assertEquals(0, cursor.getInt(4));
        }

        try (Cursor cursor = database.rawQuery(
                "SELECT user_id, weight, notes FROM weigh_ins WHERE id = 12",
                null
        )) {
            assertTrue(cursor.moveToFirst());
            assertEquals(7L, cursor.getLong(0));
            assertEquals(265.0, cursor.getDouble(1), 0.0001);
            assertEquals("Keep this record", cursor.getString(2));
        }
    }

    /**
     * Reproduces the original schema independently of current onCreate().
     */
    private void createVersionOneTables() {
        database.execSQL(
                "CREATE TABLE users ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "username TEXT NOT NULL UNIQUE, "
                        + "password TEXT NOT NULL, "
                        + "goal_weight REAL, "
                        + "phone_number TEXT)"
        );

        database.execSQL(
                "CREATE TABLE weigh_ins ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                        + "user_id INTEGER NOT NULL, "
                        + "weight REAL NOT NULL, "
                        + "date TEXT NOT NULL, "
                        + "time TEXT NOT NULL, "
                        + "mood INTEGER, "
                        + "notes TEXT, "
                        + "FOREIGN KEY(user_id) REFERENCES users(id))"
        );
    }
}