package com.rental.repository;

import java.util.Map;

import com.rental.infrastructure.StructuredLogger;

/** Identifies a database row that cannot be mapped safely into a domain object. */
public class MappingException extends RuntimeException {
    public MappingException(String message, Throwable cause) {
        super(message, cause);
        StructuredLogger.application().log(StructuredLogger.Level.ERROR, "db.mapping.failed",
                Map.of("error", "malformed_record"));
    }
}
