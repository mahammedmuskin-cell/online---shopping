package com.shopping.orderservice.exception;

import org.springframework.http.HttpStatus;

/**
 * Thrown when communication with USER-SERVICE or PRODUCT-SERVICE fails or times out.
 */
public class ServiceCommunicationException extends RuntimeException {

    private final HttpStatus status;

    public ServiceCommunicationException(String message) {
        this(message, HttpStatus.SERVICE_UNAVAILABLE);
    }

    public ServiceCommunicationException(String message, HttpStatus status) {
        super(message);
        this.status = status;
    }

    public ServiceCommunicationException(String message, Throwable cause) {
        this(message, HttpStatus.SERVICE_UNAVAILABLE, cause);
    }

    public ServiceCommunicationException(String message, HttpStatus status, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
