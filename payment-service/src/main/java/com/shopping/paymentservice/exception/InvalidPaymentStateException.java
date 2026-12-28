package com.shopping.paymentservice.exception;

/**
 * Thrown when an order is not eligible for payment (for example CONFIRMED, CANCELLED, or PAYMENT_FAILED).
 */
public class InvalidPaymentStateException extends RuntimeException {

    public InvalidPaymentStateException(String message) {
        super(message);
    }
}
