package com.rental;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;

import com.rental.infrastructure.Database;
import com.rental.infrastructure.Pbkdf2PasswordHasher;
import com.rental.infrastructure.StructuredLogger;
import com.rental.repository.DatabaseException;
import com.rental.repository.ItemRepository;
import com.rental.repository.RentalRepository;
import com.rental.repository.UserRepository;
import com.rental.service.AuthService;
import com.rental.service.RentalService;
import com.rental.transport.Menu;

/**
 * Entry point of the Rental Tracker CLI.
 */
public class App {

    /** Returns the banner text (kept separate from main() so it is easy to test). */
    public static String banner() {
        return "=== Rental tracker ===";
    }

    /** JVM calls this method first when the program starts. */
    public static void main(String[] args) {
        try (Database database = new Database(Path.of("data", "app.db"))) {
            UserRepository users = new UserRepository(database);
            ItemRepository items = new ItemRepository(database);
            RentalRepository rentals = new RentalRepository(database);
            RentalService service = new RentalService(users, items, rentals);
            AuthService auth = new AuthService(users, new Pbkdf2PasswordHasher());
            new Menu(service, auth, users, items).run();
        } catch (DatabaseException | SQLException exception) {
            StructuredLogger.application().log(StructuredLogger.Level.ERROR, "app.start.failed",
                    Map.of("error", exception.getClass().getSimpleName()));
            System.err.println("The application could not start because the database is unavailable.");
        } catch (RuntimeException exception) {
            StructuredLogger.application().log(StructuredLogger.Level.ERROR, "app.start.failed",
                    Map.of("error", exception.getClass().getSimpleName()));
            System.err.println("The application could not start because of an unexpected error.");
        }
    }
}