package com.nightowl.devtrack.exception;

/**
 * Thrown when creating or renaming an entity would violate a uniqueness rule. Mapped to HTTP 409.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
