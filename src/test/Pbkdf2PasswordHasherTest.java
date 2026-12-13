import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import com.rental.infrastructure.Pbkdf2PasswordHasher;

/** Tests password hash encoding and verification. */
class Pbkdf2PasswordHasherTest {

    @Test
    void hashesUseDistinctSaltsAndRejectInvalidCredentials() {
        Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher();
        String first = hasher.hash("same password");
        String second = hasher.hash("same password");

        assertNotEquals(first, second);
        assertTrue(hasher.matches("same password", first));
        assertFalse(hasher.matches("different password", first));
        assertFalse(hasher.matches("same password", "not-a-valid-hash"));
    }
}
