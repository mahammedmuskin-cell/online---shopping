package com.onlineshopping.user;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.onlineshopping.user.dto.UserRegistrationRequest;
import com.onlineshopping.user.dto.UserResponse;
import com.onlineshopping.user.dto.UserUpdateRequest;
import com.onlineshopping.user.entity.User;
import com.onlineshopping.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    void shouldRegisterEncryptPasswordFetchUpdateSearchAndDeleteUser() throws Exception {
        UserRegistrationRequest registerRequest = new UserRegistrationRequest(
                "Aarav Sharma",
                "Aarav.Sharma@Example.com",
                "Secret@123",
                "+919876543210",
                "42 MG Road, Bengaluru");

        MvcResult registerResult = mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name", is("Aarav Sharma")))
                .andExpect(jsonPath("$.email", is("aarav.sharma@example.com")))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();

        UserResponse created = objectMapper.readValue(
                registerResult.getResponse().getContentAsString(), UserResponse.class);

        User stored = userRepository.findById(created.getId()).orElseThrow();
        assertNotEquals("Secret@123", stored.getPassword());
        assertTrue(stored.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("Secret@123", stored.getPassword()));

        mockMvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].password").doesNotExist());

        mockMvc.perform(get("/users/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is("aarav.sharma@example.com")))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(get("/users/search").param("name", "aarav"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        UserUpdateRequest updateRequest = new UserUpdateRequest(
                "Aarav Kumar Sharma",
                "aarav.sharma@example.com",
                null,
                "9876543211",
                "101 Indiranagar, Bengaluru");

        mockMvc.perform(put("/users/{id}", created.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name", is("Aarav Kumar Sharma")))
                .andExpect(jsonPath("$.phone", is("9876543211")))
                .andExpect(jsonPath("$.password").doesNotExist());

        mockMvc.perform(delete("/users/{id}", created.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", is("User deleted successfully")));

        mockMvc.perform(get("/users/{id}", created.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRejectDuplicateEmailAndInvalidFields() throws Exception {
        UserRegistrationRequest valid = new UserRegistrationRequest(
                "Priya Nair",
                "priya@example.com",
                "StrongPass1",
                "9123456789",
                "12 Park Street, Kolkata");

        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(valid)))
                .andExpect(status().isConflict());

        UserRegistrationRequest invalid = new UserRegistrationRequest(
                "A",
                "not-an-email",
                "123",
                "abc",
                "");

        mockMvc.perform(post("/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.phone").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }
}
