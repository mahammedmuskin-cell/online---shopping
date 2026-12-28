package com.shopping.orderservice.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle states of an order with explicit valid transition rules.
 */
public enum OrderStatus {

    PENDING_PAYMENT,
    CONFIRMED,
    PAYMENT_FAILED,
    CANCELLED;

    public boolean canTransitionTo(OrderStatus target) {
        if (target == null || target == this) {
            return false;
        }
        return switch (this) {
            case PENDING_PAYMENT -> EnumSet.of(CONFIRMED, PAYMENT_FAILED, CANCELLED).contains(target);
            case CONFIRMED -> Set.of(CANCELLED).contains(target);
            case PAYMENT_FAILED, CANCELLED -> false;
        };
    }

    public boolean isCancellable() {
        return this == PENDING_PAYMENT || this == CONFIRMED;
    }
}
