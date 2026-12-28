package com.shopping.apigateway.exception;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.netty.channel.ConnectTimeoutException;
import io.netty.handler.timeout.TimeoutException;
import java.io.IOException;
import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.cloud.gateway.support.NotFoundException;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Global reactive exception handler returning sanitized JSON error responses at the Gateway.
 */
@Component
@Order(-2)
public class GatewayExceptionHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayExceptionHandler.class);

    private final ObjectMapper objectMapper;

    public GatewayExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        ErrorDetails details = resolveErrorDetails(ex);
        String path = exchange.getRequest().getURI().getRawPath();

        log.warn("Gateway error on {} {}: status={} reason={}",
                exchange.getRequest().getMethod(), path, details.status().value(), details.message());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", details.status().value());
        body.put("error", details.status().getReasonPhrase());
        body.put("message", details.message());
        body.put("path", path);

        byte[] payload;
        try {
            payload = objectMapper.writeValueAsBytes(body);
        } catch (JsonProcessingException jsonEx) {
            payload = ("{\"status\":" + details.status().value()
                    + ",\"message\":\"Gateway error\"}").getBytes(StandardCharsets.UTF_8);
        }

        exchange.getResponse().setStatusCode(details.status());
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(payload);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private ErrorDetails resolveErrorDetails(Throwable ex) {
        if (ex instanceof NotFoundException) {
            return new ErrorDetails(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Requested microservice is not currently available in service discovery");
        }
        if (hasCause(ex, ConnectTimeoutException.class) || hasCause(ex, TimeoutException.class)
                || hasCause(ex, java.util.concurrent.TimeoutException.class)) {
            return new ErrorDetails(
                    HttpStatus.GATEWAY_TIMEOUT,
                    "Downstream microservice timed out before responding");
        }
        if (hasCause(ex, ConnectException.class)) {
            return new ErrorDetails(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to connect to downstream microservice");
        }
        if (ex instanceof ResponseStatusException rse) {
            HttpStatusCode code = rse.getStatusCode();
            HttpStatus httpStatus = HttpStatus.resolve(code.value());
            if (httpStatus == null) {
                httpStatus = HttpStatus.BAD_GATEWAY;
            }
            String message = switch (httpStatus) {
                case NOT_FOUND -> "No route or resource found for the requested path";
                case SERVICE_UNAVAILABLE -> "Downstream microservice is currently unavailable";
                case GATEWAY_TIMEOUT -> "Downstream microservice timed out";
                default -> rse.getReason() != null ? rse.getReason() : httpStatus.getReasonPhrase();
            };
            return new ErrorDetails(httpStatus, message);
        }
        if (hasCause(ex, IOException.class)) {
            return new ErrorDetails(
                    HttpStatus.BAD_GATEWAY,
                    "Communication error while forwarding request to downstream microservice");
        }
        return new ErrorDetails(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected gateway error occurred");
    }

    private boolean hasCause(Throwable ex, Class<? extends Throwable> targetType) {
        Throwable current = ex;
        while (current != null) {
            if (targetType.isInstance(current)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private record ErrorDetails(HttpStatus status, String message) {
    }
}
