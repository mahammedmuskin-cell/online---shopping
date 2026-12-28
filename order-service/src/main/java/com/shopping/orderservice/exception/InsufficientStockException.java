package com.shopping.orderservice.exception;

/**
 * Thrown when available product stock cannot fulfill the requested quantity.
 */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
