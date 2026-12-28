package com.onlineshopping.product.exception;

/**
 * Thrown when attempting to create or rename a product to an already existing name.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
