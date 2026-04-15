package com.xiaozhi.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class PasswordHashTest {

    @Test
    void saltedPasswordsAndLegacy() {
        String a = PasswordHash.hash("Example123!"),
            b = PasswordHash.hash("Example123!");
        assertNotEquals(a, b);
        assertTrue(PasswordHash.matches("Example123!", a));
        assertFalse(PasswordHash.matches("wrong", a));
        assertTrue(PasswordHash.matches("hello", "5d41402abc4b2a76b9719d911017c592"));
        assertFalse(PasswordHash.matches("x", "broken"));
    }
}
