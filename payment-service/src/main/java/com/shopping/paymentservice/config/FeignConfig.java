package com.shopping.paymentservice.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopping.paymentservice.exception.InvalidPaymentStateException;
import com.shopping.paymentservice.exception.ResourceNotFoundException;
import com.shopping.paymentservice.exception.ServiceCommunicationException;
import feign.Response;
import feign.codec.ErrorDecoder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

/**
 * Custom Feign ErrorDecoder translating ORDER-SERVICE HTTP errors into domain exceptions.
 */
@Configuration
public class FeignConfig {

    @Bean
    public ErrorDecoder feignErrorDecoder(ObjectMapper objectMapper) {
        return (methodKey, response) -> {
            String message = extractErrorMessage(response, objectMapper);
            return switch (response.status()) {
                case 404 -> new ResourceNotFoundException(message);
                case 409 -> new InvalidPaymentStateException(message);
                case 400 -> new IllegalArgumentException(message);
                case 503 -> new ServiceCommunicationException(
                        "ORDER-SERVICE unavailable (" + methodKey + "): " + message,
                        HttpStatus.SERVICE_UNAVAILABLE);
                default -> new ServiceCommunicationException(
                        "ORDER-SERVICE error (" + response.status() + " on " + methodKey + "): " + message,
                        HttpStatus.BAD_GATEWAY);
            };
        };
    }

    private String extractErrorMessage(Response response, ObjectMapper objectMapper) {
        if (response.body() == null) {
            return "Downstream error with HTTP status " + response.status();
        }
        try (InputStream is = response.body().asInputStream()) {
            String bodyText = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            if (!bodyText.isBlank()) {
                JsonNode root = objectMapper.readTree(bodyText);
                if (root.hasNonNull("message")) {
                    return root.get("message").asText();
                }
                return bodyText;
            }
        } catch (IOException ignored) {
            // Fall through to generic status message
        }
        return "Downstream error with HTTP status " + response.status();
    }
}
