package com.rental.service;

/** Represents a readable account registration or login failure. */
public class AuthenticationException extends RuntimeException {
    /** Creates an authentication failure with a user-readable message. */
    public AuthenticationException(String message) {
        super(message);
    }

    /** Creates an authentication failure while retaining its internal cause. */
    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
