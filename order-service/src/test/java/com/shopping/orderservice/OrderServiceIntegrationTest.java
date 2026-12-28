package com.shopping.orderservice;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopping.orderservice.client.ProductServiceClient;
import com.shopping.orderservice.client.UserServiceClient;
import com.shopping.orderservice.dto.OrderItemRequest;
import com.shopping.orderservice.dto.OrderPaymentStatusRequest;
import com.shopping.orderservice.dto.OrderPaymentStatusRequest.PaymentOutcome;
import com.shopping.orderservice.dto.OrderRequest;
import com.shopping.orderservice.dto.OrderResponse;
import com.shopping.orderservice.dto.OrderStatusUpdateRequest;
import com.shopping.orderservice.dto.ProductDto;
import com.shopping.orderservice.dto.UserDto;
import com.shopping.orderservice.entity.OrderStatus;
import com.shopping.orderservice.exception.InsufficientStockException;
import com.shopping.orderservice.exception.ResourceNotFoundException;
import com.shopping.orderservice.exception.ServiceCommunicationException;
import com.shopping.orderservice.repository.OrderRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @MockitoBean
    private UserServiceClient userServiceClient;

    @MockitoBean
    private ProductServiceClient productServiceClient;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
    }

    @Test
    void shouldPlaceSingleProductOrderAndRetrieveByIdAndUser() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(10L))
                .thenReturn(new ProductDto(10L, "Wireless Headphones", "Electronics", new BigDecimal("2499.00"), 15));
        when(productServiceClient.reduceStock(10L, 2))
                .thenReturn(new ProductDto(10L, "Wireless Headphones", "Electronics", new BigDecimal("2499.00"), 13));

        OrderRequest request = new OrderRequest(1L, List.of(new OrderItemRequest(10L, 2)));

        MvcResult result = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId", is(1)))
                .andExpect(jsonPath("$.status", is("PENDING_PAYMENT")))
                .andExpect(jsonPath("$.totalAmount", is(4998.0)))
                .andExpect(jsonPath("$.orderItems", hasSize(1)))
                .andExpect(jsonPath("$.orderItems[0].subtotal", is(4998.0)))
                .andReturn();

        OrderResponse created = objectMapper.readValue(
                result.getResponse().getContentAsString(), OrderResponse.class);

        verify(productServiceClient, times(1)).reduceStock(10L, 2);

        mockMvc.perform(get("/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/orders/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(created.getId().intValue())));

        mockMvc.perform(get("/orders/user/{userId}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void shouldPlaceMultiProductOrderAndCalculateTotalAccurately() throws Exception {
        when(userServiceClient.getUserById(2L))
                .thenReturn(new UserDto(2L, "Priya", "priya@example.com", "9123456789", "Kolkata"));
        when(productServiceClient.getProductById(1L))
                .thenReturn(new ProductDto(1L, "Keyboard", "Electronics", new BigDecimal("1499.50"), 10));
        when(productServiceClient.getProductById(2L))
                .thenReturn(new ProductDto(2L, "Mouse", "Electronics", new BigDecimal("799.25"), 20));
        when(productServiceClient.reduceStock(anyLong(), anyInt()))
                .thenReturn(new ProductDto());

        OrderRequest request = new OrderRequest(2L, List.of(
                new OrderItemRequest(1L, 2),
                new OrderItemRequest(2L, 3)
        ));

        // 2 * 1499.50 + 3 * 799.25 = 2999.00 + 2397.75 = 5396.75
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount", is(5396.75)))
                .andExpect(jsonPath("$.orderItems", hasSize(2)));

        verify(productServiceClient).reduceStock(1L, 2);
        verify(productServiceClient).reduceStock(2L, 3);
    }

    @Test
    void shouldRejectInvalidUserId() throws Exception {
        when(userServiceClient.getUserById(999L))
                .thenThrow(new ResourceNotFoundException("User not found with id: 999"));

        OrderRequest request = new OrderRequest(999L, List.of(new OrderItemRequest(1L, 1)));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());

        verify(productServiceClient, never()).reduceStock(anyLong(), anyInt());
    }

    @Test
    void shouldRejectInvalidProductId() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(888L))
                .thenThrow(new ResourceNotFoundException("Product not found with id: 888"));

        OrderRequest request = new OrderRequest(1L, List.of(new OrderItemRequest(888L, 1)));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());

        verify(productServiceClient, never()).reduceStock(anyLong(), anyInt());
    }

    @Test
    void shouldRejectInsufficientStockAndInvalidQuantity() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(1L))
                .thenReturn(new ProductDto(1L, "Keyboard", "Electronics", new BigDecimal("1000.00"), 2));

        OrderRequest overStock = new OrderRequest(1L, List.of(new OrderItemRequest(1L, 5)));
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overStock)))
                .andExpect(status().isConflict());

        verify(productServiceClient, never()).reduceStock(anyLong(), anyInt());

        OrderRequest badQty = new OrderRequest(1L, List.of(new OrderItemRequest(1L, 0)));
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badQty)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldCompensateEarlierStockReservationsWhenLaterReservationFails() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(1L))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 10));
        when(productServiceClient.getProductById(2L))
                .thenReturn(new ProductDto(2L, "Item Two", "Cat", new BigDecimal("300.00"), 10));

        when(productServiceClient.reduceStock(1L, 2))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 8));
        when(productServiceClient.reduceStock(2L, 3))
                .thenThrow(new InsufficientStockException("Concurrent stock depletion for product 2"));

        OrderRequest request = new OrderRequest(1L, List.of(
                new OrderItemRequest(1L, 2),
                new OrderItemRequest(2L, 3)
        ));

        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());

        verify(productServiceClient, times(1)).restoreStock(eq(1L), eq(2));
        verify(productServiceClient, never()).restoreStock(eq(2L), anyInt());
        assertEquals(0, orderRepository.count());
    }

    @Test
    void shouldCancelOrderRestoreStockAndPreventRepeatedCancellation() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(1L))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 10));
        when(productServiceClient.reduceStock(1L, 4))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 6));
        when(productServiceClient.restoreStock(1L, 4))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 10));

        OrderRequest request = new OrderRequest(1L, List.of(new OrderItemRequest(1L, 4)));
        MvcResult createResult = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        OrderResponse created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), OrderResponse.class);

        mockMvc.perform(delete("/orders/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CANCELLED")));

        verify(productServiceClient, times(1)).restoreStock(1L, 4);

        // Second cancellation must fail with 409 Conflict and NOT restore stock again
        mockMvc.perform(delete("/orders/{id}", created.getId()))
                .andExpect(status().isConflict());

        verify(productServiceClient, times(1)).restoreStock(1L, 4);
    }

    @Test
    void shouldValidateOrderStatusTransitionsAndHandleDownstreamOutage() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(1L))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 10));
        when(productServiceClient.reduceStock(1L, 1))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 9));

        OrderRequest request = new OrderRequest(1L, List.of(new OrderItemRequest(1L, 1)));
        MvcResult createResult = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andReturn();

        OrderResponse created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), OrderResponse.class);

        // Valid transition: PENDING_PAYMENT -> CONFIRMED
        mockMvc.perform(put("/orders/{id}/status", created.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderStatusUpdateRequest(OrderStatus.CONFIRMED))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CONFIRMED")));

        // Invalid transition: CONFIRMED -> PENDING_PAYMENT
        mockMvc.perform(put("/orders/{id}/status", created.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderStatusUpdateRequest(OrderStatus.PENDING_PAYMENT))))
                .andExpect(status().isConflict());

        // Downstream unavailable should return 503
        when(userServiceClient.getUserById(55L))
                .thenThrow(new ServiceCommunicationException("USER-SERVICE unavailable"));
        mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderRequest(55L, List.of(new OrderItemRequest(1L, 1))))))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void shouldHandlePaymentSuccessAndPreventDuplicatePaymentOrCancellationAfterFailure() throws Exception {
        when(userServiceClient.getUserById(1L))
                .thenReturn(new UserDto(1L, "Aarav", "aarav@example.com", "9876543210", "Bengaluru"));
        when(productServiceClient.getProductById(1L))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 10));
        when(productServiceClient.reduceStock(1L, 2))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 8));
        when(productServiceClient.restoreStock(1L, 2))
                .thenReturn(new ProductDto(1L, "Item One", "Cat", new BigDecimal("500.00"), 10));

        // 1. Order confirmed on SUCCESS without stock restoration
        MvcResult r1 = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderRequest(1L, List.of(new OrderItemRequest(1L, 2))))))
                .andExpect(status().isCreated())
                .andReturn();
        OrderResponse order1 = objectMapper.readValue(r1.getResponse().getContentAsString(), OrderResponse.class);

        mockMvc.perform(put("/orders/{id}/payment-status", order1.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderPaymentStatusRequest(PaymentOutcome.SUCCESS))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CONFIRMED")));

        verify(productServiceClient, never()).restoreStock(anyLong(), anyInt());

        // Duplicate payment outcome on CONFIRMED order must be rejected
        mockMvc.perform(put("/orders/{id}/payment-status", order1.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderPaymentStatusRequest(PaymentOutcome.SUCCESS))))
                .andExpect(status().isConflict());

        // 2. Order marked PAYMENT_FAILED on FAILED and restores stock exactly once
        MvcResult r2 = mockMvc.perform(post("/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderRequest(1L, List.of(new OrderItemRequest(1L, 2))))))
                .andExpect(status().isCreated())
                .andReturn();
        OrderResponse order2 = objectMapper.readValue(r2.getResponse().getContentAsString(), OrderResponse.class);

        mockMvc.perform(put("/orders/{id}/payment-status", order2.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderPaymentStatusRequest(PaymentOutcome.FAILED))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PAYMENT_FAILED")));

        verify(productServiceClient, times(1)).restoreStock(1L, 2);

        // Duplicate failure notification or cancel must not restore stock again
        mockMvc.perform(put("/orders/{id}/payment-status", order2.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new OrderPaymentStatusRequest(PaymentOutcome.FAILED))))
                .andExpect(status().isConflict());

        mockMvc.perform(delete("/orders/{id}", order2.getId()))
                .andExpect(status().isConflict());

        verify(productServiceClient, times(1)).restoreStock(1L, 2);
    }
}
