package com.onlineshopping.product.exception;

/**
 * Thrown when requested stock exceeds available product quantity.
 */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String message) {
        super(message);
    }
}
