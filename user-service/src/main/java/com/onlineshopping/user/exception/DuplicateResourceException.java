package com.onlineshopping.user.exception;

/**
 * Thrown when attempting to register or update a user with an already used email.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
