package com.rental.repository;

import java.util.Map;

import com.rental.infrastructure.StructuredLogger;

/** Identifies an expected database row that could not be found. */
public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
        StructuredLogger.application().log(StructuredLogger.Level.WARN, "record.not_found",
                Map.of("error", "not_found"));
    }
}
