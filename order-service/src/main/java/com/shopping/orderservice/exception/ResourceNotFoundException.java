package com.shopping.orderservice.exception;

/**
 * Thrown when an order, user, or product resource does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
