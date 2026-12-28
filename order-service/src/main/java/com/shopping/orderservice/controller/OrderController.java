package com.shopping.orderservice.controller;

import com.shopping.orderservice.dto.OrderPaymentStatusRequest;
import com.shopping.orderservice.dto.OrderRequest;
import com.shopping.orderservice.dto.OrderResponse;
import com.shopping.orderservice.dto.OrderStatusUpdateRequest;
import com.shopping.orderservice.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing order placement, lookup, status update, and cancellation APIs.
 */
@RestController
@RequestMapping("/orders")
@Tag(name = "Order Management", description = "Order placement, retrieval, status transition, and stock-restoring cancellation APIs")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Place a new order", description = "Validates user and products, reserves stock in Product Service, and creates an order in PENDING_PAYMENT state.")
    public ResponseEntity<OrderResponse> placeOrder(@Valid @RequestBody OrderRequest request) {
        OrderResponse created = orderService.placeOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    @Operation(summary = "Get all orders", description = "Returns all orders with their line items.")
    public ResponseEntity<List<OrderResponse>> getAllOrders() {
        return ResponseEntity.ok(orderService.getAllOrders());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get order by ID", description = "Returns an order and its line items by order ID.")
    public ResponseEntity<OrderResponse> getOrderById(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.getOrderById(id));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Get orders by user ID", description = "Returns all orders placed by the specified user.")
    public ResponseEntity<List<OrderResponse>> getOrdersByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(orderService.getOrdersByUserId(userId));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "Update order status", description = "Applies a valid lifecycle status transition to an existing order.")
    public ResponseEntity<OrderResponse> updateOrderStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderStatusUpdateRequest request) {
        return ResponseEntity.ok(orderService.updateOrderStatus(id, request.getStatus()));
    }

    @PutMapping("/{id}/payment-status")
    @Operation(summary = "Apply payment outcome", description = "Confirms an order on payment SUCCESS or marks it PAYMENT_FAILED and restores reserved stock on FAILED.")
    public ResponseEntity<OrderResponse> updatePaymentStatus(
            @PathVariable Long id,
            @Valid @RequestBody OrderPaymentStatusRequest request) {
        return ResponseEntity.ok(orderService.processPaymentStatus(id, request.getPaymentStatus()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancel an order", description = "Cancels an eligible order and restores reserved product stock.")
    public ResponseEntity<OrderResponse> cancelOrder(@PathVariable Long id) {
        return ResponseEntity.ok(orderService.cancelOrder(id));
    }
}
