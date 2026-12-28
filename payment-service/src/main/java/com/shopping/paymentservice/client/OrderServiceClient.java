package com.shopping.paymentservice.client;

import com.shopping.paymentservice.dto.OrderDto;
import com.shopping.paymentservice.dto.OrderPaymentStatusRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Declarative Feign REST client communicating with ORDER-SERVICE via Eureka discovery.
 */
@FeignClient(name = "ORDER-SERVICE")
public interface OrderServiceClient {

    @GetMapping("/orders/{id}")
    OrderDto getOrderById(@PathVariable("id") Long id);

    @PutMapping("/orders/{id}/payment-status")
    OrderDto updatePaymentStatus(
            @PathVariable("id") Long id,
            @RequestBody OrderPaymentStatusRequest request);
}
