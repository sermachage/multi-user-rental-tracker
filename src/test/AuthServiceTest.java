import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.rental.domain.User;
import com.rental.infrastructure.Database;
import com.rental.infrastructure.Pbkdf2PasswordHasher;
import com.rental.repository.UserRepository;
import com.rental.service.AuthService;
import com.rental.service.AuthenticationException;

/** Tests account registration and login against real SQLite. */
class AuthServiceTest {

    @Test
    void registrationStoresAHashAndLoginAcceptsThePassword(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            UserRepository users = new UserRepository(database);
            AuthService auth = new AuthService(users, new Pbkdf2PasswordHasher());
            String password = "correct horse battery staple";

            User registered = auth.register("liisa", password);
            User stored = users.findByUsername("liisa").orElseThrow();

            assertNotEquals(password, stored.password());
            assertTrue(stored.password().startsWith("pbkdf2-sha256$"));
            assertFalse(registered.toString().contains(stored.password()));
            assertEquals(registered, stored);
            assertEquals(stored, auth.login("liisa", password));

            String log = Files.readString(Path.of("data", "app.log"));
            assertTrue(log.contains("user.registered"));
            assertTrue(log.contains("auth.login.succeeded"));
            assertFalse(log.contains(password));
            assertFalse(log.contains(stored.password()));
        }
    }

    @Test
    void duplicateUsernameGetsAReadableMessage(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            AuthService auth = new AuthService(new UserRepository(database), new Pbkdf2PasswordHasher());
            auth.register("liisa", "first password");

            AuthenticationException exception = assertThrows(AuthenticationException.class,
                    () -> auth.register("liisa", "another password"));

            assertEquals("That username is already taken.", exception.getMessage());
        }
    }

    @Test
    void unknownUsernameAndWrongPasswordUseTheSameMessage(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            AuthService auth = new AuthService(new UserRepository(database), new Pbkdf2PasswordHasher());
            auth.register("liisa", "correct password");

            AuthenticationException wrongPassword = assertThrows(AuthenticationException.class,
                    () -> auth.login("liisa", "wrong password"));
            AuthenticationException unknownUser = assertThrows(AuthenticationException.class,
                    () -> auth.login("unknown", "wrong password"));

            assertEquals("Invalid username or password.", wrongPassword.getMessage());
            assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
        }
    }

    @Test
    void registrationRequiresUsernameAndPassword(@TempDir Path temp) throws Exception {
        try (Database database = new Database(temp.resolve("app.db"))) {
            AuthService auth = new AuthService(new UserRepository(database), new Pbkdf2PasswordHasher());

            assertEquals("username cannot be empty", assertThrows(AuthenticationException.class,
                    () -> auth.register("  ", "some password")).getMessage());
            assertEquals("password cannot be empty", assertThrows(AuthenticationException.class,
                    () -> auth.register("liisa", "  ")).getMessage());
        }
    }
}
