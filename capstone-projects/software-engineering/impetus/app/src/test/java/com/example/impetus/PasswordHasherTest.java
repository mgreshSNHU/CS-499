package com.example.impetus;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    public void correctPasswordVerifies() {
        String record = hasher.hash("Capstone-Test-123!");

        assertTrue(hasher.verify("Capstone-Test-123!", record));
    }

    @Test
    public void incorrectPasswordIsRejected() {
        String record = hasher.hash("Capstone-Test-123!");

        assertFalse(hasher.verify("Wrong-password", record));
    }

    @Test
    public void samePasswordReceivesDifferentSalts() {
        String first = hasher.hash("Same-password");
        String second = hasher.hash("Same-password");

        assertNotEquals(first.split("\\$")[2], second.split("\\$")[2]);
        assertNotEquals(first, second);

        assertTrue(hasher.verify("Same-password", first));
        assertTrue(hasher.verify("Same-password", second));
    }

    @Test
    public void malformedRecordsAreRejected() {
        assertFalse(hasher.verify("password", ""));
        assertFalse(hasher.verify("password", "password"));
        assertFalse(hasher.verify(
                "password",
                "pbkdf2-sha256$600000$invalid!$invalid!"
        ));
        assertFalse(hasher.verify(
                "password",
                "pbkdf2-sha256$600000$AA==$AA=="
        ));
        assertFalse(hasher.verify(
                "password",
                "pbkdf2-sha256$999999999$AA==$AA=="
        ));
    }

    @Test
    public void preservesUnicodeAndSurroundingSpaces() {
        String password = " Café-密碼-123! ";
        String record = hasher.hash(password);

        assertTrue(hasher.verify(password, record));
        assertFalse(hasher.verify(password.trim(), record));
    }

    @Test
    public void nullVerificationInputsAreRejected() {
        assertFalse(hasher.verify(null, "record"));
        assertFalse(hasher.verify("password", null));
    }
}