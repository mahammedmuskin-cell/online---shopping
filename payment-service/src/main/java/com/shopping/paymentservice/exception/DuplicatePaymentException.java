package com.shopping.paymentservice.exception;

/**
 * Thrown when attempting a duplicate successful payment for the same order.
 */
public class DuplicatePaymentException extends RuntimeException {

    public DuplicatePaymentException(String message) {
        super(message);
    }
}
