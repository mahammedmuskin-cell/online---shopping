package com.shopping.paymentservice.service;

import com.shopping.paymentservice.client.OrderServiceClient;
import com.shopping.paymentservice.dto.OrderDto;
import com.shopping.paymentservice.dto.OrderPaymentStatusRequest;
import com.shopping.paymentservice.dto.PaymentRequest;
import com.shopping.paymentservice.dto.PaymentResponse;
import com.shopping.paymentservice.entity.Payment;
import com.shopping.paymentservice.entity.PaymentStatus;
import com.shopping.paymentservice.exception.DuplicatePaymentException;
import com.shopping.paymentservice.exception.InvalidPaymentStateException;
import com.shopping.paymentservice.exception.ResourceNotFoundException;
import com.shopping.paymentservice.exception.ServiceCommunicationException;
import com.shopping.paymentservice.repository.PaymentRepository;
import feign.FeignException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Simulated payment workflow coordinating with ORDER-SERVICE via Eureka/OpenFeign.
 */
@Service
public class PaymentServiceImpl implements PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private static final String EXPECTED_ORDER_STATUS = "PENDING_PAYMENT";

    private final PaymentRepository paymentRepository;
    private final OrderServiceClient orderServiceClient;
    private final TransactionTemplate transactionTemplate;

    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            OrderServiceClient orderServiceClient,
            TransactionTemplate transactionTemplate) {
        this.paymentRepository = paymentRepository;
        this.orderServiceClient = orderServiceClient;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public PaymentResponse processPayment(PaymentRequest request) {
        Long orderId = request.getOrderId();

        if (paymentRepository.existsByOrderIdAndPaymentStatus(orderId, PaymentStatus.SUCCESS)) {
            throw new DuplicatePaymentException("Order " + orderId + " has already been paid successfully");
        }

        OrderDto order = fetchOrderOrThrow(orderId);
        if (!EXPECTED_ORDER_STATUS.equals(order.getStatus())) {
            throw new InvalidPaymentStateException(
                    "Order " + orderId + " cannot be paid because its current status is " + order.getStatus());
        }

        BigDecimal authoritativeAmount = order.getTotalAmount();
        if (authoritativeAmount == null || authoritativeAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidPaymentStateException("Order " + orderId + " has an invalid total amount");
        }

        Payment pendingAttempt = createPendingAttempt(orderId, authoritativeAmount, request);
        boolean simulateFailure = Boolean.TRUE.equals(request.getSimulateFailure());

        if (simulateFailure) {
            return handleSimulatedFailure(pendingAttempt);
        }
        return handleSimulatedSuccess(pendingAttempt);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getAllPayments() {
        return paymentRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentResponse getPaymentById(Long id) {
        Payment payment = paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found with id: " + id));
        return mapToResponse(payment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsByOrderId(Long orderId) {
        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private Payment createPendingAttempt(Long orderId, BigDecimal amount, PaymentRequest request) {
        Payment payment = new Payment();
        payment.setOrderId(orderId);
        payment.setAmount(amount);
        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setTransactionReference(generateSimulatedReference());

        Payment saved = transactionTemplate.execute(status -> paymentRepository.saveAndFlush(payment));
        if (saved == null) {
            throw new IllegalStateException("Failed to persist initial PENDING payment attempt");
        }
        return saved;
    }

    private PaymentResponse handleSimulatedSuccess(Payment attempt) {
        try {
            notifyOrderService(attempt.getOrderId(), "SUCCESS");
        } catch (RuntimeException ex) {
            // Do not falsely mark payment SUCCESS if order confirmation failed
            attempt.setPaymentStatus(PaymentStatus.FAILED);
            attempt.setFailureReason("Order confirmation failed; payment marked FAILED for reconciliation: " + ex.getMessage());
            transactionTemplate.execute(status -> paymentRepository.saveAndFlush(attempt));
            throw ex;
        }

        attempt.setPaymentStatus(PaymentStatus.SUCCESS);
        attempt.setFailureReason(null);
        Payment completed = transactionTemplate.execute(status -> paymentRepository.saveAndFlush(attempt));
        log.info("Simulated payment SUCCESS id={} orderId={} amount={} ref={}",
                completed.getId(), completed.getOrderId(), completed.getAmount(), completed.getTransactionReference());
        return mapToResponse(completed);
    }

    private PaymentResponse handleSimulatedFailure(Payment attempt) {
        String reason = "Simulated payment failure (academic demo)";
        try {
            notifyOrderService(attempt.getOrderId(), "FAILED");
        } catch (RuntimeException ex) {
            attempt.setPaymentStatus(PaymentStatus.FAILED);
            attempt.setFailureReason(reason + "; order stock-restoration notification failed: " + ex.getMessage());
            transactionTemplate.execute(status -> paymentRepository.saveAndFlush(attempt));
            throw ex;
        }

        attempt.setPaymentStatus(PaymentStatus.FAILED);
        attempt.setFailureReason(reason);
        Payment failed = transactionTemplate.execute(status -> paymentRepository.saveAndFlush(attempt));
        log.info("Simulated payment FAILED id={} orderId={} ref={}",
                failed.getId(), failed.getOrderId(), failed.getTransactionReference());
        return mapToResponse(failed);
    }

    private OrderDto fetchOrderOrThrow(Long orderId) {
        try {
            OrderDto order = orderServiceClient.getOrderById(orderId);
            if (order == null || order.getId() == null) {
                throw new ResourceNotFoundException("Order not found with id: " + orderId);
            }
            return order;
        } catch (ResourceNotFoundException | InvalidPaymentStateException | ServiceCommunicationException | IllegalArgumentException ex) {
            throw ex;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Order not found with id: " + orderId);
        } catch (FeignException ex) {
            throw mapFeignFailure(ex);
        } catch (RuntimeException ex) {
            throw new ServiceCommunicationException(
                    "Unable to reach ORDER-SERVICE: " + ex.getMessage(), HttpStatus.SERVICE_UNAVAILABLE, ex);
        }
    }

    private void notifyOrderService(Long orderId, String paymentOutcome) {
        try {
            orderServiceClient.updatePaymentStatus(orderId, new OrderPaymentStatusRequest(paymentOutcome));
        } catch (ResourceNotFoundException | InvalidPaymentStateException | ServiceCommunicationException | IllegalArgumentException ex) {
            throw ex;
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Order not found with id: " + orderId);
        } catch (FeignException.Conflict ex) {
            throw new InvalidPaymentStateException("Order state conflict while updating payment status for order " + orderId);
        } catch (FeignException ex) {
            throw mapFeignFailure(ex);
        } catch (RuntimeException ex) {
            throw new ServiceCommunicationException(
                    "Unable to reach ORDER-SERVICE while applying payment outcome: " + ex.getMessage(),
                    HttpStatus.SERVICE_UNAVAILABLE,
                    ex);
        }
    }

    private ServiceCommunicationException mapFeignFailure(FeignException ex) {
        HttpStatus status = ex.status() >= 500 ? HttpStatus.BAD_GATEWAY : HttpStatus.SERVICE_UNAVAILABLE;
        return new ServiceCommunicationException(
                "Communication failure with ORDER-SERVICE: " + ex.getMessage(), status, ex);
    }

    private String generateSimulatedReference() {
        return "SIM-PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
    }

    private PaymentResponse mapToResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getPaymentStatus(),
                payment.getTransactionReference(),
                payment.getFailureReason(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }
}
