package com.shopping.orderservice.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Service-to-service request DTO for reporting a payment outcome to Order Service.
 */
public class OrderPaymentStatusRequest {

    public enum PaymentOutcome {
        SUCCESS,
        FAILED
    }

    @NotNull(message = "Payment status is required")
    private PaymentOutcome paymentStatus;

    public OrderPaymentStatusRequest() {
    }

    public OrderPaymentStatusRequest(PaymentOutcome paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public PaymentOutcome getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(PaymentOutcome paymentStatus) {
        this.paymentStatus = paymentStatus;
    }
}
