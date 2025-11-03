package com.example.errorevent.model;

/**
 * Severity levels for error events
 */
public enum ErrorSeverity {
    CRITICAL,  // System failures, out of memory, database down
    HIGH,      // Security issues, data access failures, payment errors
    MEDIUM,    // Validation errors, business logic errors
    LOW        // Minor issues, warnings
}

