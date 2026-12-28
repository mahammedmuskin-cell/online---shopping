package com.shopping.orderservice.service;

import com.shopping.orderservice.client.ProductServiceClient;
import com.shopping.orderservice.client.UserServiceClient;
import com.shopping.orderservice.dto.OrderItemRequest;
import com.shopping.orderservice.dto.OrderItemResponse;
import com.shopping.orderservice.dto.OrderPaymentStatusRequest.PaymentOutcome;
import com.shopping.orderservice.dto.OrderRequest;
import com.shopping.orderservice.dto.OrderResponse;
import com.shopping.orderservice.dto.ProductDto;
import com.shopping.orderservice.dto.UserDto;
import com.shopping.orderservice.entity.Order;
import com.shopping.orderservice.entity.OrderItem;
import com.shopping.orderservice.entity.OrderStatus;
import com.shopping.orderservice.exception.InsufficientStockException;
import com.shopping.orderservice.exception.InvalidOrderStateException;
import com.shopping.orderservice.exception.ResourceNotFoundException;
import com.shopping.orderservice.exception.ServiceCommunicationException;
import com.shopping.orderservice.repository.OrderRepository;
import feign.FeignException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Business logic implementation for Order Service with saga-style stock compensation.
 */
@Service
public class OrderServiceImpl implements OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private final OrderRepository orderRepository;
    private final UserServiceClient userServiceClient;
    private final ProductServiceClient productServiceClient;
    private final TransactionTemplate transactionTemplate;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            UserServiceClient userServiceClient,
            ProductServiceClient productServiceClient,
            TransactionTemplate transactionTemplate) {
        this.orderRepository = orderRepository;
        this.userServiceClient = userServiceClient;
        this.productServiceClient = productServiceClient;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public OrderResponse placeOrder(OrderRequest request) {
        // 1. Verify user exists in USER-SERVICE
        UserDto user = fetchUserOrThrow(request.getUserId());
        log.debug("Verified user id={} email='{}' for order placement", user.getId(), user.getEmail());

        // 2. Merge duplicate product IDs while preserving request order
        Map<Long, Integer> requestedQuantities = mergeRequestedItems(request.getItems());

        // 3. Fetch product details and validate stock availability upfront
        Order order = new Order();
        order.setUserId(request.getUserId());
        order.setOrderDate(LocalDateTime.now());
        order.setStatus(OrderStatus.PENDING_PAYMENT);

        BigDecimal totalAmount = BigDecimal.ZERO;
        List<ReservedItem> itemsToReserve = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : requestedQuantities.entrySet()) {
            Long productId = entry.getKey();
            Integer quantity = entry.getValue();

            ProductDto product = fetchProductOrThrow(productId);
            if (product.getQuantity() == null || product.getQuantity() < quantity) {
                throw new InsufficientStockException(
                        "Insufficient stock for product '" + product.getName()
                                + "' (id=" + productId + "). Available: "
                                + (product.getQuantity() != null ? product.getQuantity() : 0)
                                + ", Requested: " + quantity);
            }

            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            totalAmount = totalAmount.add(subtotal);

            OrderItem item = new OrderItem(productId, product.getName(), quantity, unitPrice, subtotal);
            order.addOrderItem(item);
            itemsToReserve.add(new ReservedItem(productId, quantity));
        }
        order.setTotalAmount(totalAmount);

        // 4. Reserve stock in PRODUCT-SERVICE; compensate earlier reservations if any item fails
        List<ReservedItem> reservedItems = new ArrayList<>();
        try {
            for (ReservedItem item : itemsToReserve) {
                reserveProductStock(item.productId(), item.quantity());
                reservedItems.add(item);
            }
        } catch (RuntimeException ex) {
            log.warn("Stock reservation failed; compensating {} already reserved items", reservedItems.size());
            compensateReservedStock(reservedItems);
            throw ex;
        }

        // 5. Persist order in order_db inside a local transaction; compensate stock if DB save fails
        try {
            Order saved = transactionTemplate.execute(status -> orderRepository.saveAndFlush(order));
            if (saved == null) {
                throw new IllegalStateException("Order persistence returned null");
            }
            log.info("Placed order id={} for userId={} totalAmount={} status={}",
                    saved.getId(), saved.getUserId(), saved.getTotalAmount(), saved.getStatus());
            return mapToResponse(saved);
        } catch (RuntimeException ex) {
            log.error("Order persistence failed after stock reservation; compensating all reserved stock", ex);
            compensateReservedStock(reservedItems);
            throw ex;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        Order order = findOrderOrThrow(id);
        return mapToResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersByUserId(Long userId) {
        return orderRepository.findByUserIdOrderByOrderDateDesc(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public OrderResponse updateOrderStatus(Long id, OrderStatus newStatus) {
        Order order = findOrderOrThrow(id);
        OrderStatus currentStatus = order.getStatus();

        if (!currentStatus.canTransitionTo(newStatus)) {
            throw new InvalidOrderStateException(
                    "Invalid status transition for order " + id + ": " + currentStatus + " -> " + newStatus);
        }

        if (newStatus == OrderStatus.CANCELLED || newStatus == OrderStatus.PAYMENT_FAILED) {
            return performStockRestoringTransition(order, newStatus);
        }

        Order updated = transactionTemplate.execute(status -> {
            order.setStatus(newStatus);
            return orderRepository.saveAndFlush(order);
        });
        log.info("Updated order id={} status {} -> {}", id, currentStatus, newStatus);
        return mapToResponse(updated);
    }

    @Override
    public OrderResponse processPaymentStatus(Long id, PaymentOutcome paymentStatus) {
        Order order = findOrderOrThrow(id);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderStateException(
                    "Payment status cannot be applied to order " + id
                            + " because current status is " + order.getStatus());
        }

        if (paymentStatus == PaymentOutcome.SUCCESS) {
            Order confirmed = transactionTemplate.execute(status -> {
                order.setStatus(OrderStatus.CONFIRMED);
                return orderRepository.saveAndFlush(order);
            });
            log.info("Confirmed order id={} after successful payment", id);
            return mapToResponse(confirmed);
        }

        return performStockRestoringTransition(order, OrderStatus.PAYMENT_FAILED);
    }

    @Override
    public OrderResponse cancelOrder(Long id) {
        Order order = findOrderOrThrow(id);
        if (!order.getStatus().isCancellable()) {
            throw new InvalidOrderStateException(
                    "Order " + id + " cannot be cancelled in status " + order.getStatus());
        }
        return performStockRestoringTransition(order, OrderStatus.CANCELLED);
    }

    private OrderResponse performStockRestoringTransition(Order order, OrderStatus targetStatus) {
        List<ReservedItem> restoredItems = new ArrayList<>();
        try {
            for (OrderItem item : order.getOrderItems()) {
                restoreProductStock(item.getProductId(), item.getQuantity());
                restoredItems.add(new ReservedItem(item.getProductId(), item.getQuantity()));
            }
        } catch (RuntimeException ex) {
            log.error("Failed restoring stock during transition of order id={} to {} (restored {} items before failure)",
                    order.getId(), targetStatus, restoredItems.size(), ex);
            throw ex;
        }

        Order updated = transactionTemplate.execute(status -> {
            order.setStatus(targetStatus);
            return orderRepository.saveAndFlush(order);
        });
        log.info("Transitioned order id={} to {} and restored stock for {} items",
                order.getId(), targetStatus, restoredItems.size());
        return mapToResponse(updated);
    }

    private Map<Long, Integer> mergeRequestedItems(List<OrderItemRequest> items) {
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (OrderItemRequest item : items) {
            if (item.getQuantity() == null || item.getQuantity() <= 0) {
                throw new IllegalArgumentException("Quantity must be greater than zero");
            }
            merged.merge(item.getProductId(), item.getQuantity(), Integer::sum);
        }
        return merged;
    }

    private UserDto fetchUserOrThrow(Long userId) {
        try {
            UserDto user = userServiceClient.getUserById(userId);
            if (user == null || user.getId() == null) {
                throw new ResourceNotFoundException("User not found with id: " + userId);
            }
            return user;
        } catch (ResourceNotFoundException | ServiceCommunicationException | IllegalArgumentException ex) {
            throw ex;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("User not found with id: " + userId);
        } catch (FeignException ex) {
            throw mapFeignFailure("USER-SERVICE", ex);
        } catch (RuntimeException ex) {
            throw new ServiceCommunicationException(
                    "Unable to reach USER-SERVICE: " + ex.getMessage(), HttpStatus.SERVICE_UNAVAILABLE, ex);
        }
    }

    private ProductDto fetchProductOrThrow(Long productId) {
        try {
            ProductDto product = productServiceClient.getProductById(productId);
            if (product == null || product.getId() == null) {
                throw new ResourceNotFoundException("Product not found with id: " + productId);
            }
            return product;
        } catch (ResourceNotFoundException | ServiceCommunicationException | IllegalArgumentException ex) {
            throw ex;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        } catch (FeignException ex) {
            throw mapFeignFailure("PRODUCT-SERVICE", ex);
        } catch (RuntimeException ex) {
            throw new ServiceCommunicationException(
                    "Unable to reach PRODUCT-SERVICE: " + ex.getMessage(), HttpStatus.SERVICE_UNAVAILABLE, ex);
        }
    }

    private void reserveProductStock(Long productId, Integer quantity) {
        try {
            productServiceClient.reduceStock(productId, quantity);
        } catch (InsufficientStockException | ResourceNotFoundException | ServiceCommunicationException | IllegalArgumentException ex) {
            throw ex;
        } catch (FeignException.Conflict ex) {
            throw new InsufficientStockException("Insufficient stock while reserving product id: " + productId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found with id: " + productId);
        } catch (FeignException ex) {
            throw mapFeignFailure("PRODUCT-SERVICE", ex);
        } catch (RuntimeException ex) {
            throw new ServiceCommunicationException(
                    "Failed reserving stock in PRODUCT-SERVICE: " + ex.getMessage(), HttpStatus.SERVICE_UNAVAILABLE, ex);
        }
    }

    private void restoreProductStock(Long productId, Integer quantity) {
        try {
            productServiceClient.restoreStock(productId, quantity);
        } catch (ResourceNotFoundException | ServiceCommunicationException | IllegalArgumentException ex) {
            throw ex;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Product not found while restoring stock for id: " + productId);
        } catch (FeignException ex) {
            throw mapFeignFailure("PRODUCT-SERVICE", ex);
        } catch (RuntimeException ex) {
            throw new ServiceCommunicationException(
                    "Failed restoring stock in PRODUCT-SERVICE: " + ex.getMessage(), HttpStatus.SERVICE_UNAVAILABLE, ex);
        }
    }

    private void compensateReservedStock(List<ReservedItem> reservedItems) {
        for (int i = reservedItems.size() - 1; i >= 0; i--) {
            ReservedItem item = reservedItems.get(i);
            try {
                productServiceClient.restoreStock(item.productId(), item.quantity());
                log.info("Compensated stock for productId={} quantity={}", item.productId(), item.quantity());
            } catch (Exception ex) {
                log.error("Compensation failed for productId={} quantity={}: {}",
                        item.productId(), item.quantity(), ex.getMessage());
            }
        }
    }

    private ServiceCommunicationException mapFeignFailure(String serviceName, FeignException ex) {
        HttpStatus status = ex.status() >= 500 ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
        return new ServiceCommunicationException(
                "Communication failure with " + serviceName + ": " + ex.getMessage(), status, ex);
    }

    private Order findOrderOrThrow(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
    }

    private OrderResponse mapToResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getOrderItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getId(),
                        item.getProductId(),
                        item.getProductName(),
                        item.getQuantity(),
                        item.getPrice(),
                        item.getSubtotal()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getOrderDate(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                itemResponses
        );
    }

    private record ReservedItem(Long productId, Integer quantity) {
    }
}
