package com.nightowl.devtrack.exception;

/**
 * Thrown when a request is well-formed but violates a domain rule. Mapped to HTTP 422.
 */
public class BusinessRuleViolationException extends RuntimeException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
