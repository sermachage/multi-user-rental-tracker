import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Scanner;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rental.domain.Item;
import com.rental.infrastructure.Database;
import com.rental.infrastructure.Pbkdf2PasswordHasher;
import com.rental.repository.*;
import com.rental.service.AuthService;
import com.rental.service.RentalService;
import com.rental.transport.Menu;

/** Ensures internal failure details are not shown to users. */
class MenuErrorHandlingTest {
    @Test
    void databaseFailureShowsFriendlyMessageWithoutInternalDetails(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            AuthService auth = new AuthService(users, new Pbkdf2PasswordHasher());
            auth.register("liisa", "password");
            RentalService service = new RentalService(users, items, rentals) {
                @Override
                public List<Item> inventory(long ownerId) {
                    throw new DatabaseException("internal database path", new SQLException("secret SQL detail"));
                }
            };
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            PrintStream originalOut = System.out;

            try {
                System.setOut(new PrintStream(output, true, StandardCharsets.UTF_8));
                new Menu(service, auth, users, items,
                        new Scanner("1\nliisa\npassword\n2\n5\n")).run();
            } finally {
                System.setOut(originalOut);
            }

            String message = output.toString(StandardCharsets.UTF_8);
            assertTrue(message.contains("The database could not complete the operation."));
            assertFalse(message.contains("internal database path"));
            assertFalse(message.contains("secret SQL detail"));
        }
    }
}
