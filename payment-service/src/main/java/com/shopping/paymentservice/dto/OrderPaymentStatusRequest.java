package com.shopping.paymentservice.dto;

/**
 * Payload sent to ORDER-SERVICE PUT /orders/{id}/payment-status.
 */
public class OrderPaymentStatusRequest {

    private String paymentStatus;

    public OrderPaymentStatusRequest() {
    }

    public OrderPaymentStatusRequest(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(String paymentStatus) {
        this.paymentStatus = paymentStatus;
    }
}
