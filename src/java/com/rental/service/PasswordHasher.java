package com.rental.service;

/** Defines password hashing operations used by account workflows. */
public interface PasswordHasher {
    /** Hashes a plaintext password for storage. */
    String hash(String password);

    /** Checks a plaintext password against its encoded hash. */
    boolean matches(String password, String encodedHash);
}
