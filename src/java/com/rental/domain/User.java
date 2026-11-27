package com.rental.domain;

import java.time.LocalDateTime;

/**
 * A person in the system: the item owner OR a renter (one table for both roles).
 *
 * <p>This is a Java "record": a compact immutable data class. The compiler generates the
 * constructor, getters (e.g. {@code user.username()}), equals, hashCode and toString.
 * Immutable = fields can never change after creation, which avoids a whole class of bugs.
 *
 * <p>Registration field rules live here and are called by the service before persistence. The
 * record constructor remains unvalidated so repository constraint tests can build invalid rows.
 *
 * @param id        database id; {@code null} until the row has been saved
 * @param username  unique login/display name
 * @param password  password hash for accounts that can log in; legacy renter records may be null
 * @param createdAt set by the database; {@code null} until the row has been saved
 */
public record User(Long id, String username, String password, LocalDateTime createdAt) {

    /** Validates and normalizes a username for registration. */
    public static String validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username cannot be empty");
        }
        return username.trim();
    }

    /** Validates a plaintext password before hashing it for registration. */
    public static void validatePassword(String password) {
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("password cannot be empty");
        }
    }

    /** Convenience factory for a brand-new, not-yet-saved user (no id, no timestamp). */
    public static User newUser(String username) {
        return new User(null, username, null, null);
    }

    /** Creates a new account with its already-hashed password. */
    public static User newUser(String username, String passwordHash) {
        return new User(null, username, passwordHash, null);
    }

    /** Returns account details without exposing the stored password hash. */
    @Override
    public String toString() {
        return "User[id=" + id + ", username=" + username + ", password=[REDACTED], createdAt="
                + createdAt + "]";
    }
}