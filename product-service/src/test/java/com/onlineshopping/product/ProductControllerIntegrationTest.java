package com.onlineshopping.product;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onlineshopping.product.dto.ProductRequest;
import com.onlineshopping.product.dto.ProductResponse;
import com.onlineshopping.product.repository.ProductRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
    }

    @Test
    void shouldCreateFetchUpdateSearchAndDeleteProduct() throws Exception {
        ProductRequest createRequest = new ProductRequest(
                "Wireless Mouse",
                "Ergonomic 2.4GHz wireless mouse",
                "Electronics",
                new BigDecimal("799.00"),
                15,
                "https://example.com/mouse.jpg");

        MvcResult createResult = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Wireless Mouse")))
                .andExpect(jsonPath("$.category", is("Electronics")))
                .andExpect(jsonPath("$.quantity", is(15)))
                .andReturn();

        ProductResponse created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), ProductResponse.class);

        mockMvc.perform(get("/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/products/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(created.getId().intValue())))
                .andExpect(jsonPath("$.price", is(799.0)));

        mockMvc.perform(get("/products/search").param("name", "mouse"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/products/category/{category}", "electronics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        ProductRequest updateRequest = new ProductRequest(
                "Wireless Mouse Pro",
                "Updated ergonomic wireless mouse",
                "Electronics",
                new BigDecimal("999.00"),
                20,
                "https://example.com/mouse-pro.jpg");

        mockMvc.perform(put("/products/{id}", created.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Wireless Mouse Pro")))
                .andExpect(jsonPath("$.quantity", is(20)));

        mockMvc.perform(put("/products/{id}/reduce-stock", created.getId()).param("quantity", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity", is(15)));

        mockMvc.perform(put("/products/{id}/restore-stock", created.getId()).param("quantity", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity", is(18)));

        mockMvc.perform(delete("/products/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("Product deleted successfully")));

        mockMvc.perform(get("/products/{id}", created.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectNegativePriceAndQuantity() throws Exception {
        ProductRequest invalidRequest = new ProductRequest(
                "Invalid Product",
                "Should fail validation",
                "Books",
                new BigDecimal("-10.00"),
                -5,
                null);

        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.price").exists())
                .andExpect(jsonPath("$.validationErrors.quantity").exists());
    }

    @Test
    void shouldRejectDuplicateProductNameAndInsufficientStock() throws Exception {
        ProductRequest createRequest = new ProductRequest(
                "USB-C Hub",
                "6-in-1 USB-C adapter",
                "Electronics",
                new BigDecimal("1499.00"),
                2,
                null);

        MvcResult createResult = mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andReturn();

        ProductResponse created = objectMapper.readValue(
                createResult.getResponse().getContentAsString(), ProductResponse.class);

        mockMvc.perform(post("/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isConflict());

        mockMvc.perform(put("/products/{id}/reduce-stock", created.getId()).param("quantity", "10"))
                .andExpect(status().isConflict());
    }
}
