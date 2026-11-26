package com.rental.infrastructure;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

/** Appends timestamped, single-line structured events to the shared application log. */
public final class StructuredLogger {
    private static final StructuredLogger APPLICATION = new StructuredLogger(Path.of("data", "app.log"));

    /** Severity carried by each event. */
    public enum Level {
        INFO,
        WARN,
        ERROR
    }

    private final Path logPath;

    /** Creates a logger that appends entries to the specified file. */
    public StructuredLogger(Path logPath) {
        this.logPath = logPath;
    }

    /** Returns the process-wide logger used by application layers. */
    public static StructuredLogger application() {
        return APPLICATION;
    }

    /** Writes a structured event and its context fields. */
    public synchronized void log(Level level, String event, Map<String, ?> fields) {
        if (level == null || event == null || !event.matches("[a-z][a-z0-9_.-]*") || fields == null) {
            throw new IllegalArgumentException("Invalid structured log entry");
        }

        StringBuilder line = new StringBuilder()
                .append(Instant.now())
                .append(" | ")
                .append(String.format("%-5s", level.name()))
                .append(" | ")
                .append(event);
        new TreeMap<>(fields).forEach((key, value) -> {
            if (key == null || !key.matches("[a-z][a-z0-9_]*")) {
                throw new IllegalArgumentException("Invalid structured log field");
            }
            String safeValue = isSensitiveKey(key) ? "[REDACTED]" : escape(String.valueOf(value));
            line.append(" | ").append(key).append('=').append(safeValue);
        });
        line.append(System.lineSeparator());

        try {
            Path parent = logPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(logPath, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not write structured log", exception);
        }
    }

    private static boolean isSensitiveKey(String key) {
        String normalized = key.toLowerCase();
        return normalized.contains("password") || normalized.contains("credential")
                || normalized.contains("secret");
    }

    private static String escape(String value) {
        return value.replace("%", "%25")
                .replace("|", "%7C")
                .replace("\r", "%0D")
                .replace("\n", "%0A")
                .replace(" ", "%20")
                .replace("\t", "%09");
    }
}
