package com.onlineshopping.user.exception;

/**
 * Thrown when a requested user does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
