package com.sriram.my.todo.app.exception;

/**
 * Thrown when a requested resource (e.g., Todo by ID) cannot be found.
 * Maps to HTTP 404 via the GlobalExceptionHandler.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
