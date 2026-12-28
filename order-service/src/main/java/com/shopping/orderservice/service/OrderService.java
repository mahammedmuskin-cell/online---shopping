package com.shopping.orderservice.service;

import com.shopping.orderservice.dto.OrderPaymentStatusRequest.PaymentOutcome;
import com.shopping.orderservice.dto.OrderRequest;
import com.shopping.orderservice.dto.OrderResponse;
import com.shopping.orderservice.entity.OrderStatus;
import java.util.List;

/**
 * Service interface defining order placement, retrieval, status management, and cancellation.
 */
public interface OrderService {

    OrderResponse placeOrder(OrderRequest request);

    List<OrderResponse> getAllOrders();

    OrderResponse getOrderById(Long id);

    List<OrderResponse> getOrdersByUserId(Long userId);

    OrderResponse updateOrderStatus(Long id, OrderStatus newStatus);

    OrderResponse processPaymentStatus(Long id, PaymentOutcome paymentStatus);

    OrderResponse cancelOrder(Long id);
}
