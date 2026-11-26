package com.rental.service;

import java.util.Optional;

import com.rental.domain.User;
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
            throw new AuthenticationException(exception.getMessage(), exception);
        }
        if (users.findByUsername(normalizedUsername).isPresent()) {
            throw new AuthenticationException("That username is already taken.");
        }

        try {
            return users.insert(User.newUser(normalizedUsername, passwordHasher.hash(password)));
        } catch (ConstraintViolationException exception) {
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
            return user.get();
        }
        throw invalidCredentials();
    }

    private static AuthenticationException invalidCredentials() {
        return new AuthenticationException("Invalid username or password.");
    }
}
