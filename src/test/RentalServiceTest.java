import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rental.domain.*;
import com.rental.infrastructure.Database;
import com.rental.repository.*;
import com.rental.service.RentalService;

/** Tests the main rental workflow against real SQLite. */
class RentalServiceTest {
    @Test
    void listsRentsAndReturnsAnItem(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item item = service.listItem(owner.id(), "Ladder", "6 steps", 5);
            Rental rental = service.rent(renter.id(), item.itemId(), 3);
            assertEquals(RentalStatus.ACTIVE, rental.status());
            assertEquals(ItemStatus.RENTED, items.findById(item.itemId()).orElseThrow().status());

            Rental closed = service.confirmReturn(owner.id(), rental.rentalId());
            assertEquals(RentalStatus.CLOSED, closed.status());
            assertEquals(ItemStatus.AVAILABLE, items.findById(item.itemId()).orElseThrow().status());
        }
    }

    @Test
    void reusesExistingRenter(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item first = service.listItem(owner.id(), "Ladder", "Tall", 5);
            Item second = service.listItem(owner.id(), "Drill", "Cordless", 8);
            Rental one = service.rent(renter.id(), first.itemId(), 2);
            Rental two = service.rent(renter.id(), second.itemId(), 2);
            assertEquals(renter.id(), one.renterId());
            assertEquals(renter.id(), two.renterId());
        }
    }

    @Test
    void delistedRentedItemStaysUnlistedOnReturn(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item item = service.listItem(owner.id(), "Tent", "Camping", 10);
            Rental rental = service.rent(renter.id(), item.itemId(), 2);
            service.delist(owner.id(), item.itemId());
            assertThrows(IllegalStateException.class,
                    () -> service.relist(owner.id(), item.itemId()));
            service.confirmReturn(owner.id(), rental.rentalId());
            assertEquals(ItemStatus.UNLISTED, items.findById(item.itemId()).orElseThrow().status());
            assertEquals(ItemStatus.AVAILABLE, service.relist(owner.id(), item.itemId()).status());
        }
    }

    @Test
    void rejectsRentingAnUnavailableItem(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item item = service.listItem(owner.id(), "Sander", "Fine", 4);
            service.delist(owner.id(), item.itemId());
            assertThrows(IllegalStateException.class,
                    () -> service.rent(renter.id(), item.itemId(), 1));
        }
    }

    @Test
    void serviceProvidesMenuRecordDetailsAndClassifiesFailures(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item item = service.listItem(owner.id(), "Ladder", "6 steps", 5);
            Rental rental = service.rent(renter.id(), item.itemId(), 1);

            assertEquals(owner, service.findItemOwner(item));
            assertEquals(item.itemId(), service.findRentalItem(owner.id(), rental).itemId());
            assertEquals(renter, service.findRentalRenter(rental));
            assertEquals(RentalService.ErrorCategory.NOT_FOUND,
                    service.errorCategory(new NotFoundException("missing")));
            assertEquals(RentalService.ErrorCategory.CONSTRAINT,
                    service.errorCategory(new ConstraintViolationException("conflict", null)));
            assertEquals(RentalService.ErrorCategory.MAPPING,
                    service.errorCategory(new MappingException("invalid row", null)));
            assertEquals(RentalService.ErrorCategory.DATABASE,
                    service.errorCategory(new DatabaseException("database failure", null)));
            assertEquals(RentalService.ErrorCategory.OTHER,
                    service.errorCategory(new IllegalArgumentException("invalid")));
        }
    }

    @Test
    void listingsIncludeAvailableItemsFromOtherOwnersOnly(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User currentUser = users.insert(User.newUser("liisa"));
            User otherOwner = users.insert(User.newUser("meelis"));
            Item ownListing = service.listItem(currentUser.id(), "Own ladder", "Tall", 5);
            Item otherAvailable = service.listItem(otherOwner.id(), "Other tent", "Camping", 8);
            Item otherUnlisted = service.listItem(otherOwner.id(), "Other drill", "Cordless", 4);
            service.delist(otherOwner.id(), otherUnlisted.itemId());

            assertEquals(List.of(otherAvailable), service.availableListings(currentUser.id()));
            assertEquals(List.of(ownListing), service.inventory(currentUser.id()));
        }
    }

    @Test
    void renterCannotRentTheirOwnItem(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            Item item = service.listItem(owner.id(), "Ladder", "Tall", 5);

            assertThrows(IllegalStateException.class,
                    () -> service.rent(owner.id(), item.itemId(), 1));
            assertTrue(rentals.findActiveByOwner(owner.id()).isEmpty());
            assertEquals(ItemStatus.AVAILABLE, items.findById(item.itemId()).orElseThrow().status());
        }
    }

    @Test
    void invalidListingAndRentalInputsNeverReachPersistence(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item item = service.listItem(owner.id(), "Ladder", "Tall", 5);

            assertEquals("cost per day cannot be negative", assertThrows(IllegalArgumentException.class,
                    () -> service.listItem(owner.id(), "Drill", "Cordless", -1)).getMessage());
            assertEquals("rental duration must be at least 1 day",
                    assertThrows(IllegalArgumentException.class,
                            () -> service.rent(renter.id(), item.itemId(), 0)).getMessage());

            assertEquals(1, items.findByOwner(owner.id()).size());
            assertTrue(rentals.findActiveByOwner(owner.id()).isEmpty());
            assertEquals(ItemStatus.AVAILABLE, items.findById(item.itemId()).orElseThrow().status());
        }
    }

    @Test
    void rentalRejectsReferencesThatDoNotExist(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User renter = users.insert(User.newUser("meelis"));

            assertThrows(NotFoundException.class, () -> service.rent(renter.id(), 999L, 1));
            assertThrows(NotFoundException.class, () -> service.rent(999L, 1L, 1));
            assertTrue(rentals.findActiveByOwner(renter.id()).isEmpty());
        }
    }

    @Test
    void onlyItemOwnerCanDelistRelistOrConfirmReturn(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = service(database, users, items, rentals);

            User owner = users.insert(User.newUser("liisa"));
            User renter = users.insert(User.newUser("meelis"));
            Item item = service.listItem(owner.id(), "Tent", "Camping", 8);
            Rental rental = service.rent(renter.id(), item.itemId(), 2);

            assertThrows(NotFoundException.class, () -> service.delist(renter.id(), item.itemId()));
            assertThrows(NotFoundException.class, () -> service.relist(renter.id(), item.itemId()));
            assertThrows(NotFoundException.class,
                    () -> service.confirmReturn(renter.id(), rental.rentalId()));

            assertEquals(ItemStatus.RENTED, items.findById(item.itemId()).orElseThrow().status());
            assertEquals(RentalStatus.ACTIVE, rentals.findById(rental.rentalId()).orElseThrow().status());
        }
    }

    private static RentalService service(Database database, UserRepository users,
                                         ItemRepository items, RentalRepository rentals) {
        return new RentalService(users, items, rentals);
    }
}
