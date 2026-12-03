package com.rental;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Scanner;

import com.rental.infrastructure.Database;

/** Smoke test: proves Maven + JUnit are wired up correctly. */
class AppTest {

    @Test
    void bannerHasExpectedText() {
        assertEquals("=== Rental tracker ===", App.banner());
    }

    @Test
    void startsWithTemporaryDatabaseAndCreatesFirstOwner(@TempDir Path temp) throws Exception {
        Path databasePath = temp.resolve("nested/app.db");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        try (PrintStream capturedOutput = new PrintStream(output)) {
            System.setOut(capturedOutput);
            App.run(databasePath, new Scanner("owner\n5\n"));
        } finally {
            System.setOut(originalOutput);
        }

        assertTrue(output.toString().contains("Welcome, owner."));
        assertTrue(output.toString().contains("Goodbye."));
        try (Database database = new Database(databasePath);
             Statement statement = database.connection().createStatement();
             ResultSet rows = statement.executeQuery("SELECT COUNT(*) FROM app_configuration")) {
            assertTrue(rows.next());
            assertEquals(1, rows.getInt(1));
        }
    }

    @Test
    void reportsDatabaseStartupFailure(@TempDir Path temp) throws Exception {
        Path databasePath = Files.createDirectory(temp.resolve("database-directory"));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream originalOutput = System.out;
        try (PrintStream capturedOutput = new PrintStream(output)) {
            System.setOut(capturedOutput);
            App.run(databasePath, new Scanner(""));
        } finally {
            System.setOut(originalOutput);
        }

        assertTrue(output.toString().contains("The application could not start:"));
    }
}