package com.shopping.orderservice.dto;

import com.shopping.orderservice.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for updating an order's lifecycle status.
 */
public class OrderStatusUpdateRequest {

    @NotNull(message = "Order status is required")
    private OrderStatus status;

    public OrderStatusUpdateRequest() {
    }

    public OrderStatusUpdateRequest(OrderStatus status) {
        this.status = status;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        this.status = status;
    }
}
