package com.rental.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** Covers entity field validation used at the service boundary. */
class EntityValidationTest {
    private static final LocalDateTime START = LocalDateTime.of(2026, 6, 16, 14, 30);

    @Test
    void userValidationAcceptsTrimmedUsernameAndNonBlankPassword() {
        assertEquals("liisa", User.validateUsername(" liisa "));
        assertDoesNotThrow(() -> User.validatePassword("secure password"));
    }

    @Test
    void userValidationRejectsMissingUsernameAndPassword() {
        assertEquals("username cannot be empty",
                assertThrows(IllegalArgumentException.class,
                        () -> User.validateUsername(" \t")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> User.validateUsername(null));
        assertEquals("password cannot be empty",
                assertThrows(IllegalArgumentException.class,
                        () -> User.validatePassword(" \t")).getMessage());
        assertThrows(IllegalArgumentException.class, () -> User.validatePassword(null));
    }

    @Test
    void itemValidationAcceptsNormalListing() {
        assertDoesNotThrow(() -> Item.validateListing(1L, "Ladder", "6 steps", 5));
    }

    @Test
    void itemValidationRejectsInvalidOwnerTextAndNegativeCost() {
        assertEquals("owner id must be positive", assertThrows(IllegalArgumentException.class,
                () -> Item.validateListing(0L, "Ladder", "6 steps", 5)).getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> Item.validateListing(null, "Ladder", "6 steps", 5));
        assertEquals("item name cannot be empty", assertThrows(IllegalArgumentException.class,
                () -> Item.validateListing(1L, " ", "6 steps", 5)).getMessage());
        assertEquals("description cannot be empty", assertThrows(IllegalArgumentException.class,
                () -> Item.validateListing(1L, "Ladder", "\t", 5)).getMessage());
        assertEquals("cost per day cannot be negative", assertThrows(IllegalArgumentException.class,
                () -> Item.validateListing(1L, "Ladder", "6 steps", -1)).getMessage());
    }

    @Test
    void rentalValidationAcceptsPositiveIdsAndDuration() {
        assertDoesNotThrow(() -> Rental.validateNewRental(1L, 2L, START, 1));
    }

    @Test
    void rentalValidationRejectsMissingReferencesStartAndNonPositiveDuration() {
        assertEquals("item id must be positive", assertThrows(IllegalArgumentException.class,
                () -> Rental.validateNewRental(0L, 2L, START, 1)).getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> Rental.validateNewRental(null, 2L, START, 1));
        assertEquals("renter id must be positive", assertThrows(IllegalArgumentException.class,
                () -> Rental.validateNewRental(1L, 0L, START, 1)).getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> Rental.validateNewRental(1L, null, START, 1));
        assertEquals("rental start time is required", assertThrows(IllegalArgumentException.class,
                () -> Rental.validateNewRental(1L, 2L, null, 1)).getMessage());
        assertEquals("rental duration must be at least 1 day",
                assertThrows(IllegalArgumentException.class,
                        () -> Rental.validateNewRental(1L, 2L, START, 0)).getMessage());
        assertThrows(IllegalArgumentException.class,
                () -> Rental.validateNewRental(1L, 2L, START, -1));
    }
}
