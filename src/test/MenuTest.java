import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.Scanner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rental.domain.*;
import com.rental.infrastructure.Database;
import com.rental.infrastructure.Pbkdf2PasswordHasher;
import com.rental.repository.*;
import com.rental.service.AuthService;
import com.rental.service.RentalService;
import com.rental.transport.Menu;

/** Exercises account authentication and the item-listing menu flow. */
class MenuTest {
    @Test
    void usersBrowseAndRentOtherUsersListings(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = new RentalService(users, items, rentals);
            AuthService auth = new AuthService(users, new Pbkdf2PasswordHasher());

            Menu firstRun = new Menu(service, auth, users, items, new Scanner(
                    "2\nliisa\npassword\n1\nLadder\n6-step aluminium ladder\n5\n5\n"));
            firstRun.run();

            User owner = users.findByUsername("liisa").orElseThrow();
            assertEquals("liisa", owner.username());
            assertEquals(1, items.findByOwner(owner.id()).size());
            assertEquals("Ladder", items.findByOwner(owner.id()).get(0).itemName());

            User otherOwner = auth.register("meelis", "other password");
            Item otherListing = service.listItem(otherOwner.id(), "Pressure washer", "Outdoor", 8);

            new Menu(service, auth, users, items, new Scanner(
                    "1\nliisa\nwrong password\n1\nliisa\npassword\n3\n1\n3\n5\n")).run();
            assertEquals(owner, users.findByUsername("liisa").orElseThrow());
            assertEquals(otherOwner.id(), items.findById(otherListing.itemId()).orElseThrow().ownerId());
            assertEquals(ItemStatus.RENTED, items.findById(otherListing.itemId()).orElseThrow().status());
            assertEquals(owner.id(), rentals.findActiveByOwner(otherOwner.id()).get(0).renterId());
        }
    }
}
