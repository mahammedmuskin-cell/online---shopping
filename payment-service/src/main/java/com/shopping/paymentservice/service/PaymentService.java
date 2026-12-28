package com.shopping.paymentservice.service;

import com.shopping.paymentservice.dto.PaymentRequest;
import com.shopping.paymentservice.dto.PaymentResponse;
import java.util.List;

/**
 * Service interface defining simulated payment processing and lookup operations.
 */
public interface PaymentService {

    PaymentResponse processPayment(PaymentRequest request);

    List<PaymentResponse> getAllPayments();

    PaymentResponse getPaymentById(Long id);

    List<PaymentResponse> getPaymentsByOrderId(Long orderId);
}
