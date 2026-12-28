package com.shopping.apigateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class ApiGatewayApplicationTests {

    private static HttpServer mockDownstream;
    private static int mockPort;
    private static int closedPort;

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private Environment environment;

    @BeforeAll
    static void startMockDownstream() throws IOException {
        mockDownstream = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        mockPort = mockDownstream.getAddress().getPort();

        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }

        mockDownstream.createContext("/", exchange -> {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath();
            String query = exchange.getRequestURI().getRawQuery();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

            String json = String.format(
                    "{\"method\":\"%s\",\"path\":\"%s\",\"query\":\"%s\",\"bodyLength\":%d,\"echo\":%s}",
                    method,
                    path,
                    query != null ? query : "",
                    body.length(),
                    body.isBlank() ? "\"\"" : body
            );

            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        mockDownstream.start();
    }

    @AfterAll
    static void stopMockDownstream() {
        if (mockDownstream != null) {
            mockDownstream.stop(0);
        }
    }

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.cloud.discovery.client.simple.instances.USER-SERVICE[0].uri",
                () -> "http://127.0.0.1:" + mockPort);
        registry.add("spring.cloud.discovery.client.simple.instances.PRODUCT-SERVICE[0].uri",
                () -> "http://127.0.0.1:" + mockPort);
        registry.add("spring.cloud.discovery.client.simple.instances.ORDER-SERVICE[0].uri",
                () -> "http://127.0.0.1:" + mockPort);
        registry.add("spring.cloud.discovery.client.simple.instances.PAYMENT-SERVICE[0].uri",
                () -> "http://127.0.0.1:" + closedPort);
    }

    @Test
    void contextLoadsAndRoutesAndEurekaConfigExist() {
        List<String> routeIds = routeLocator.getRoutes().map(Route::getId).collectList().block();
        assertThat(routeIds).contains(
                "user-service-route",
                "product-service-route",
                "order-service-route",
                "payment-service-route"
        );
        assertThat(environment.getProperty("spring.application.name")).isEqualTo("api-gateway");
        assertThat(environment.getProperty("eureka.client.service-url.defaultZone"))
                .contains("8761/eureka");
    }

    @Test
    void shouldForwardGetAndPreserveQueryParameters() {
        webTestClient.get()
                .uri("/products/search?name=Wireless")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.method").isEqualTo("GET")
                .jsonPath("$.path").isEqualTo("/products/search")
                .jsonPath("$.query").isEqualTo("name=Wireless");
    }

    @Test
    void shouldForwardPostPutAndDeleteWithBodies() {
        webTestClient.post()
                .uri("/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"name\":\"Aarav\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.method").isEqualTo("POST")
                .jsonPath("$.path").isEqualTo("/users/register")
                .jsonPath("$.echo.name").isEqualTo("Aarav");

        webTestClient.put()
                .uri("/orders/5/status")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"status\":\"CONFIRMED\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.method").isEqualTo("PUT")
                .jsonPath("$.path").isEqualTo("/orders/5/status")
                .jsonPath("$.echo.status").isEqualTo("CONFIRMED");

        webTestClient.delete()
                .uri("/orders/5")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.method").isEqualTo("DELETE")
                .jsonPath("$.path").isEqualTo("/orders/5");
    }

    @Test
    void shouldReturnJsonErrorsForInvalidRouteAndUnavailableDownstream() {
        webTestClient.get()
                .uri("/unknown/endpoint")
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.status").isEqualTo(404)
                .jsonPath("$.path").isEqualTo("/unknown/endpoint")
                .jsonPath("$.message").isNotEmpty();

        webTestClient.get()
                .uri("/payments")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.status").isEqualTo(503)
                .jsonPath("$.path").isEqualTo("/payments")
                .jsonPath("$.message").isNotEmpty();
    }
}
