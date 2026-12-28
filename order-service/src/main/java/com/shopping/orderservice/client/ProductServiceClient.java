package com.shopping.orderservice.client;

import com.shopping.orderservice.dto.ProductDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Declarative Feign REST client communicating with PRODUCT-SERVICE via Eureka discovery.
 */
@FeignClient(name = "PRODUCT-SERVICE")
public interface ProductServiceClient {

    @GetMapping("/products/{id}")
    ProductDto getProductById(@PathVariable("id") Long id);

    @PutMapping("/products/{id}/reduce-stock")
    ProductDto reduceStock(@PathVariable("id") Long id, @RequestParam("quantity") Integer quantity);

    @PutMapping("/products/{id}/restore-stock")
    ProductDto restoreStock(@PathVariable("id") Long id, @RequestParam("quantity") Integer quantity);
}
