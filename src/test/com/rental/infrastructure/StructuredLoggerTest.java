package com.rental.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Verifies structured log formatting, field safety, and explicit write failures. */
class StructuredLoggerTest {
    @Test
    void writesUtcStructuredFieldsAndRedactsSensitiveValues(@TempDir Path temp) throws IOException {
        Path logPath = temp.resolve("nested").resolve("app.log");
        StructuredLogger logger = new StructuredLogger(logPath);

        logger.log(StructuredLogger.Level.WARN, "validation.failed", Map.of(
                "entity", "Item",
                "reason", "empty name\nforged | event",
                "password", "never log this"));

        String entry = Files.readString(logPath);
        assertTrue(entry.matches("(?s)^\\d{4}-\\d{2}-\\d{2}T[^\\n]+Z \\| WARN  \\| validation\\.failed.*"));
        assertTrue(entry.contains("entity=Item"));
        assertTrue(entry.contains("reason=empty%20name%0Aforged%20%7C%20event"));
        assertTrue(entry.contains("password=[REDACTED]"));
        assertFalse(entry.contains("never log this"));
        assertEquals(1, entry.lines().count());
    }

    @Test
    void logWriteFailuresAreNotSilentlyIgnored(@TempDir Path temp) throws IOException {
        Path directoryAsLogFile = Files.createDirectory(temp.resolve("app.log"));
        StructuredLogger logger = new StructuredLogger(directoryAsLogFile);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> logger.log(StructuredLogger.Level.INFO, "test.event", Map.of()));

        assertEquals("Could not write structured log", exception.getMessage());
    }
}
