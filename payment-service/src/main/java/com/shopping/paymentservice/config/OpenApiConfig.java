package com.shopping.paymentservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI configuration for Payment Service.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paymentServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Payment Service API (Academic Simulation)")
                        .description("Simulated Payment Processing Microservice integrated with ORDER-SERVICE via Eureka & OpenFeign")
                        .version("1.0.0")
                        .contact(new Contact().name("Online Shopping Microservices")));
    }
}
