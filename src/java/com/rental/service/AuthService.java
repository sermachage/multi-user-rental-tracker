package com.rental.service;

import java.util.Map;
import java.util.Optional;

import com.rental.domain.User;
import com.rental.infrastructure.StructuredLogger;
import com.rental.repository.ConstraintViolationException;
import com.rental.repository.UserRepository;

/** Registers accounts and authenticates users without exposing stored password hashes. */
public class AuthService {
    private final UserRepository users;
    private final PasswordHasher passwordHasher;

    /** Creates the account service with its persistence and hashing dependencies. */
    public AuthService(UserRepository users, PasswordHasher passwordHasher) {
        this.users = users;
        this.passwordHasher = passwordHasher;
    }

    /** Creates an account and stores only a salted password hash. */
    public User register(String username, String password) {
        String normalizedUsername;
        try {
            normalizedUsername = User.validateUsername(username);
            User.validatePassword(password);
        } catch (IllegalArgumentException exception) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "validation.failed",
                    Map.of("entity", "User", "reason", exception.getMessage()));
            throw new AuthenticationException(exception.getMessage(), exception);
        }
        if (users.findByUsername(normalizedUsername).isPresent()) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "operation.rejected",
                    Map.of("op", "user.register", "reason", "username_taken"));
            throw new AuthenticationException("That username is already taken.");
        }

        try {
            User registered = users.insert(User.newUser(normalizedUsername, passwordHasher.hash(password)));
            StructuredLogger.application().log(StructuredLogger.Level.INFO, "user.registered",
                    Map.of("user_id", registered.id()));
            return registered;
        } catch (ConstraintViolationException exception) {
            StructuredLogger.application().log(StructuredLogger.Level.WARN, "operation.rejected",
                    Map.of("op", "user.register", "reason", "constraint_violation"));
            throw new AuthenticationException("That username is already taken.", exception);
        }
    }

    /** Returns the matching account or a generic failure that does not reveal the username state. */
    public User login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw invalidCredentials();
        }

        Optional<User> user = users.findByUsername(username.trim());
        if (user.isPresent() && passwordHasher.matches(password, user.get().password())) {
            StructuredLogger.application().log(StructuredLogger.Level.INFO, "auth.login.succeeded",
                    Map.of("user_id", user.get().id()));
            return user.get();
        }
        throw invalidCredentials();
    }

    private static AuthenticationException invalidCredentials() {
        StructuredLogger.application().log(StructuredLogger.Level.WARN, "auth.login.failed",
                Map.of("reason", "invalid_credentials"));
        return new AuthenticationException("Invalid username or password.");
    }
}
