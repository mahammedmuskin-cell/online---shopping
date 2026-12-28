package com.shopping.paymentservice;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopping.paymentservice.client.OrderServiceClient;
import com.shopping.paymentservice.dto.OrderDto;
import com.shopping.paymentservice.dto.OrderPaymentStatusRequest;
import com.shopping.paymentservice.dto.PaymentRequest;
import com.shopping.paymentservice.dto.PaymentResponse;
import com.shopping.paymentservice.entity.PaymentMethod;
import com.shopping.paymentservice.entity.PaymentStatus;
import com.shopping.paymentservice.exception.ResourceNotFoundException;
import com.shopping.paymentservice.exception.ServiceCommunicationException;
import com.shopping.paymentservice.repository.PaymentRepository;
import java.math.BigDecimal;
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
class PaymentServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @MockitoBean
    private OrderServiceClient orderServiceClient;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
    }

    @Test
    void shouldProcessSimulatedUpiPaymentSuccessAndRetrieveHistory() throws Exception {
        when(orderServiceClient.getOrderById(10L))
                .thenReturn(new OrderDto(10L, 1L, new BigDecimal("8297.00"), "PENDING_PAYMENT"));
        when(orderServiceClient.updatePaymentStatus(eq(10L), any(OrderPaymentStatusRequest.class)))
                .thenReturn(new OrderDto(10L, 1L, new BigDecimal("8297.00"), "CONFIRMED"));

        PaymentRequest request = new PaymentRequest(10L, PaymentMethod.UPI, false);

        MvcResult result = mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderId", is(10)))
                .andExpect(jsonPath("$.amount", is(8297.0)))
                .andExpect(jsonPath("$.paymentMethod", is("UPI")))
                .andExpect(jsonPath("$.paymentStatus", is("SUCCESS")))
                .andExpect(jsonPath("$.transactionReference", startsWith("SIM-PAY-")))
                .andReturn();

        PaymentResponse created = objectMapper.readValue(
                result.getResponse().getContentAsString(), PaymentResponse.class);

        verify(orderServiceClient, times(1)).updatePaymentStatus(
                eq(10L), argThat(req -> "SUCCESS".equals(req.getPaymentStatus())));

        mockMvc.perform(get("/payments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/payments/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(created.getId().intValue())));

        mockMvc.perform(get("/payments/order/{orderId}", 10L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Duplicate successful payment for the same order must be rejected
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void shouldProcessSimulatedCardPaymentWithoutSensitiveDataAndDefaultSimulateFailureToFalse() throws Exception {
        when(orderServiceClient.getOrderById(11L))
                .thenReturn(new OrderDto(11L, 1L, new BigDecimal("1999.00"), "PENDING_PAYMENT"));
        when(orderServiceClient.updatePaymentStatus(eq(11L), any(OrderPaymentStatusRequest.class)))
                .thenReturn(new OrderDto(11L, 1L, new BigDecimal("1999.00"), "CONFIRMED"));

        String jsonWithoutSimulateFlag = "{\"orderId\": 11, \"paymentMethod\": \"CARD\"}";

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jsonWithoutSimulateFlag))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMethod", is("CARD")))
                .andExpect(jsonPath("$.paymentStatus", is("SUCCESS")))
                .andExpect(jsonPath("$.amount", is(1999.0)));
    }

    @Test
    void shouldSimulatePaymentFailureAndTriggerOrderStockRestoration() throws Exception {
        when(orderServiceClient.getOrderById(12L))
                .thenReturn(new OrderDto(12L, 2L, new BigDecimal("2499.00"), "PENDING_PAYMENT"));
        when(orderServiceClient.updatePaymentStatus(eq(12L), any(OrderPaymentStatusRequest.class)))
                .thenReturn(new OrderDto(12L, 2L, new BigDecimal("2499.00"), "PAYMENT_FAILED"));

        PaymentRequest failRequest = new PaymentRequest(12L, PaymentMethod.NET_BANKING, true);

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(failRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentStatus", is("FAILED")))
                .andExpect(jsonPath("$.failureReason").isNotEmpty());

        verify(orderServiceClient, times(1)).updatePaymentStatus(
                eq(12L), argThat(req -> "FAILED".equals(req.getPaymentStatus())));
    }

    @Test
    void shouldRejectUnknownOrderConfirmedOrderCancelledOrderAndInvalidInputs() throws Exception {
        when(orderServiceClient.getOrderById(999L))
                .thenThrow(new ResourceNotFoundException("Order not found with id: 999"));
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(999L, PaymentMethod.UPI, false))))
                .andExpect(status().isNotFound());

        when(orderServiceClient.getOrderById(20L))
                .thenReturn(new OrderDto(20L, 1L, new BigDecimal("500.00"), "CONFIRMED"));
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(20L, PaymentMethod.UPI, false))))
                .andExpect(status().isConflict());

        when(orderServiceClient.getOrderById(21L))
                .thenReturn(new OrderDto(21L, 1L, new BigDecimal("500.00"), "CANCELLED"));
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(21L, PaymentMethod.CASH_ON_DELIVERY, false))))
                .andExpect(status().isConflict());

        verify(orderServiceClient, never()).updatePaymentStatus(any(), any());

        // Invalid paymentMethod -> 400
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\": 1, \"paymentMethod\": \"BITCOIN\"}"))
                .andExpect(status().isBadRequest());

        // Invalid orderId -> 400
        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\": 0, \"paymentMethod\": \"UPI\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldHandleOrderServiceOutageWithoutFalselyMarkingPaymentSuccess() throws Exception {
        when(orderServiceClient.getOrderById(30L))
                .thenReturn(new OrderDto(30L, 1L, new BigDecimal("1200.00"), "PENDING_PAYMENT"));
        when(orderServiceClient.updatePaymentStatus(eq(30L), any(OrderPaymentStatusRequest.class)))
                .thenThrow(new ServiceCommunicationException("ORDER-SERVICE unreachable"));

        mockMvc.perform(post("/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PaymentRequest(30L, PaymentMethod.UPI, false))))
                .andExpect(status().isServiceUnavailable());

        // Verify persisted attempt was marked FAILED, never SUCCESS
        var attempts = paymentRepository.findByOrderIdOrderByCreatedAtDesc(30L);
        assertEquals(1, attempts.size());
        assertEquals(PaymentStatus.FAILED, attempts.get(0).getPaymentStatus());
    }
}
