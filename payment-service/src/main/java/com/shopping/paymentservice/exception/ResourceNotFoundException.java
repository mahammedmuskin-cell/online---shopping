package com.shopping.paymentservice.exception;

/**
 * Thrown when a requested payment or order does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
