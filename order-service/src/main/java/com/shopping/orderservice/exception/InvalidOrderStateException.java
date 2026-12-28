package com.shopping.orderservice.exception;

/**
 * Thrown when an order state transition or cancellation violates lifecycle rules.
 */
public class InvalidOrderStateException extends RuntimeException {

    public InvalidOrderStateException(String message) {
        super(message);
    }
}
