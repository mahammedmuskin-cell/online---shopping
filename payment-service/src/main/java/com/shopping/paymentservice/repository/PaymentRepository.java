package com.shopping.paymentservice.repository;

import com.shopping.paymentservice.entity.Payment;
import com.shopping.paymentservice.entity.PaymentStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Spring Data JPA repository for Payment records.
 */
@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByOrderIdOrderByCreatedAtDesc(Long orderId);

    boolean existsByOrderIdAndPaymentStatus(Long orderId, PaymentStatus paymentStatus);
}
