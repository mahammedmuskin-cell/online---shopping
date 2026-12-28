package com.shopping.paymentservice.dto;

import com.shopping.paymentservice.entity.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Request payload for creating a simulated academic payment attempt.
 * Does not accept card numbers, CVVs, PINs, or client-supplied monetary amounts.
 */
public class PaymentRequest {

    @NotNull(message = "Order ID is required")
    @Positive(message = "Order ID must be positive")
    private Long orderId;

    @NotNull(message = "Payment method is required (UPI, CARD, NET_BANKING, CASH_ON_DELIVERY)")
    private PaymentMethod paymentMethod;

    private Boolean simulateFailure = Boolean.FALSE;

    public PaymentRequest() {
    }

    public PaymentRequest(Long orderId, PaymentMethod paymentMethod, Boolean simulateFailure) {
        this.orderId = orderId;
        this.paymentMethod = paymentMethod;
        this.simulateFailure = simulateFailure != null ? simulateFailure : Boolean.FALSE;
    }

    public Long getOrderId() {
        return orderId;
    }

    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public Boolean getSimulateFailure() {
        return simulateFailure != null ? simulateFailure : Boolean.FALSE;
    }

    public void setSimulateFailure(Boolean simulateFailure) {
        this.simulateFailure = simulateFailure != null ? simulateFailure : Boolean.FALSE;
    }
}
