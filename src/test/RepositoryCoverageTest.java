package com.rental;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rental.domain.Item;
import com.rental.domain.ItemStatus;
import com.rental.domain.Rental;
import com.rental.domain.RentalStatus;
import com.rental.domain.User;
import com.rental.infrastructure.Database;
import com.rental.repository.AppConfigurationRepository;
import com.rental.repository.ConstraintViolationException;
import com.rental.repository.DatabaseException;
import com.rental.repository.ItemRepository;
import com.rental.repository.MappingException;
import com.rental.repository.NotFoundException;
import com.rental.repository.RentalRepository;
import com.rental.repository.UserRepository;

/** Exercises persistence operations and failure translation against real SQLite databases. */
class RepositoryCoverageTest {

    @Test
    void userRepositoryLooksUpAndUpdatesUsers(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("users.db"))) {
            UserRepository users = new UserRepository(database);
            User user = users.insert(User.newUser("owner"));

            assertEquals(user, users.findById(user.id()).orElseThrow());
            assertEquals(user, users.findByUsername("owner").orElseThrow());
            assertEquals(user, users.findFirst().orElseThrow());
            users.updateUsername(user.id(), "renamed");

            try (ResultSet rows = database.connection().createStatement()
                    .executeQuery("SELECT username FROM users WHERE id = " + user.id())) {
                assertTrue(rows.next());
                assertEquals("renamed", rows.getString(1));
            }
        }
    }

    @Test
    void userRepositoryTranslatesConstraintMissingRowAndMappingFailures(@TempDir Path temp)
            throws Exception {
        try (Database database = new Database(temp.resolve("user-errors.db"))) {
            UserRepository users = new UserRepository(database);
            User user = users.insert(User.newUser("owner"));

            assertThrows(ConstraintViolationException.class,
                    () -> users.insert(User.newUser("owner")));
            assertThrows(NotFoundException.class, () -> users.updateUsername(999, "missing"));
            try (Statement statement = database.connection().createStatement()) {
                statement.executeUpdate("UPDATE users SET created_at = 'invalid' WHERE id = " + user.id());
            }
            assertThrows(MappingException.class, () -> users.findById(user.id()));
        }
    }

    @Test
    void userRepositoryTranslatesUnexpectedDatabaseFailures(@TempDir Path temp) throws Exception {
        Database database = new Database(temp.resolve("closed.db"));
        UserRepository users = new UserRepository(database);
        database.connection().close();

        assertThrows(DatabaseException.class, () -> users.findById(1));
        database.close();
    }

    @Test
    void itemRepositoryPersistsQueriesAndTransfersOwnership(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("items.db"))) {
            UserRepository users = new UserRepository(database);
            User owner = users.insert(User.newUser("owner"));
            User nextOwner = users.insert(User.newUser("next-owner"));
            ItemRepository items = new ItemRepository(database);
            Item unavailable = items.insert(Item.newListing(owner.id(), "Saw", "Hand saw", 4));
            Item available = items.insert(Item.newListing(owner.id(), "Drill", "Cordless", 8));
            items.updateStatus(unavailable.withStatus(ItemStatus.RENTED));

                assertEquals(unavailable.withStatus(ItemStatus.RENTED),
                    items.findById(unavailable.itemId()).orElseThrow());
            assertEquals(2, items.findByOwner(owner.id()).size());
            assertEquals(List.of(available), items.findAvailableByOwner(owner.id()));
            items.transferOwner(owner.id(), nextOwner.id());

            try (ResultSet rows = database.connection().createStatement()
                    .executeQuery("SELECT COUNT(*) FROM listed_items WHERE owner_id = " + nextOwner.id())) {
                assertTrue(rows.next());
                assertEquals(2, rows.getInt(1));
            }
        }
    }

    @Test
    void itemRepositoryTranslatesConstraintMissingRowAndMappingFailures(@TempDir Path temp)
            throws Exception {
        try (Database database = new Database(temp.resolve("item-errors.db"))) {
            UserRepository users = new UserRepository(database);
            User owner = users.insert(User.newUser("owner"));
            ItemRepository items = new ItemRepository(database);
            Item item = items.insert(Item.newListing(owner.id(), "Saw", "Hand saw", 4));

            assertThrows(ConstraintViolationException.class,
                    () -> items.insert(Item.newListing(999L, "Bad", "Missing owner", 1)));
            assertThrows(NotFoundException.class,
                    () -> items.updateStatus(new Item(999L, owner.id(), "Missing", "", 1,
                        ItemStatus.RENTED, null)));
            try (Statement statement = database.connection().createStatement()) {
                statement.execute("PRAGMA ignore_check_constraints = ON");
                statement.executeUpdate("UPDATE listed_items SET status = 'unknown' WHERE item_id = "
                        + item.itemId());
            }
            assertThrows(MappingException.class, () -> items.findById(item.itemId()));
        }
    }

    @Test
    void rentalRepositoryTracksActiveRentalsAndReturns(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("rentals.db"))) {
            UserRepository users = new UserRepository(database);
            User owner = users.insert(User.newUser("owner"));
            User renter = users.insert(User.newUser("renter"));
            Item item = new ItemRepository(database).insert(
                    Item.newListing(owner.id(), "Saw", "Hand saw", 4));
            RentalRepository rentals = new RentalRepository(database);
            LocalDateTime start = LocalDateTime.of(2026, 1, 1, 10, 0);
            Rental rental = rentals.insert(Rental.newRental(item.itemId(), renter.id(), start, 2));

            assertEquals(rental, rentals.findById(rental.rentalId()).orElseThrow());
            assertEquals(List.of(rental), rentals.findActiveByOwner(owner.id()));
            assertTrue(rentals.hasActiveRental(item.itemId()));
            Rental closed = rental.closedAt(start.plusDays(2));
            rentals.update(closed);
            assertFalse(rentals.hasActiveRental(item.itemId()));

            try (ResultSet rows = database.connection().createStatement()
                    .executeQuery("SELECT status FROM rentals WHERE rental_id = " + rental.rentalId())) {
                assertTrue(rows.next());
                assertEquals(RentalStatus.CLOSED.dbValue(), rows.getString(1));
            }
        }
    }

    @Test
    void rentalRepositoryTranslatesConstraintMissingRowAndMappingFailures(@TempDir Path temp)
            throws Exception {
        try (Database database = new Database(temp.resolve("rental-errors.db"))) {
            RentalRepository rentals = new RentalRepository(database);
            LocalDateTime start = LocalDateTime.of(2026, 1, 1, 10, 0);
            Rental invalidRental = Rental.newRental(999L, 999L, start, 1);

            assertThrows(ConstraintViolationException.class, () -> rentals.insert(invalidRental));
            Rental missingRental = new Rental(999L, 999L, 999L, start, start.plusDays(1),
                    start.plusDays(1), RentalStatus.CLOSED);
            assertThrows(NotFoundException.class, () -> rentals.update(missingRental));
        }
    }

    @Test
    void configurationRepositoryFindsAndReplacesOwner(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("configuration.db"))) {
            AppConfigurationRepository configuration = new AppConfigurationRepository(database);
            assertTrue(configuration.findOwnerId().isEmpty());
            User owner = new UserRepository(database).insert(User.newUser("owner"));
            User replacement = new UserRepository(database).insert(User.newUser("replacement"));
            configuration.saveOwnerId(owner.id());
            assertEquals(owner.id(), configuration.findOwnerId().orElseThrow());
            configuration.saveOwnerId(replacement.id());

            try (ResultSet rows = database.connection().createStatement()
                    .executeQuery("SELECT owner_id FROM app_configuration WHERE singleton_id = 1")) {
                assertTrue(rows.next());
                assertEquals(replacement.id(), rows.getLong(1));
            }
        }
    }

    @Test
    void configurationRepositoryRejectsUnknownOwner(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("configuration-error.db"))) {
            AppConfigurationRepository configuration = new AppConfigurationRepository(database);

            assertThrows(ConstraintViolationException.class, () -> configuration.saveOwnerId(999));
        }
    }
}