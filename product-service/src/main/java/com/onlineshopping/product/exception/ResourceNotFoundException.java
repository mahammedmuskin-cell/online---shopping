package com.onlineshopping.product.exception;

/**
 * Thrown when a requested product cannot be found.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
