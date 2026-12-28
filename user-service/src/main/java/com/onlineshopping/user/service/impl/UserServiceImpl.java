package com.onlineshopping.user.service.impl;

import com.onlineshopping.user.dto.UserRegistrationRequest;
import com.onlineshopping.user.dto.UserResponse;
import com.onlineshopping.user.dto.UserUpdateRequest;
import com.onlineshopping.user.entity.User;
import com.onlineshopping.user.exception.DuplicateResourceException;
import com.onlineshopping.user.exception.ResourceNotFoundException;
import com.onlineshopping.user.repository.UserRepository;
import com.onlineshopping.user.service.UserService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic implementation for User Service.
 */
@Service
@Transactional
public class UserServiceImpl implements UserService {

    private static final Logger log = LoggerFactory.getLogger(UserServiceImpl.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserResponse registerUser(UserRegistrationRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("Email is already registered: " + normalizedEmail);
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setPhone(request.getPhone().trim());
        user.setAddress(request.getAddress().trim());

        User saved = userRepository.save(user);
        log.info("Registered user id={} email='{}'", saved.getId(), saved.getEmail());
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(Long id) {
        User user = findUserOrThrow(id);
        return mapToResponse(user);
    }

    @Override
    public UserResponse updateUser(Long id, UserUpdateRequest request) {
        User existing = findUserOrThrow(id);
        String normalizedEmail = request.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, id)) {
            throw new DuplicateResourceException("Email is already in use by another user: " + normalizedEmail);
        }

        existing.setName(request.getName().trim());
        existing.setEmail(normalizedEmail);
        existing.setPhone(request.getPhone().trim());
        existing.setAddress(request.getAddress().trim());

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            existing.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        User updated = userRepository.save(existing);
        log.info("Updated user id={} email='{}'", updated.getId(), updated.getEmail());
        return mapToResponse(updated);
    }

    @Override
    public void deleteUser(Long id) {
        User existing = findUserOrThrow(id);
        userRepository.delete(existing);
        log.info("Deleted user id={}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> searchUsersByName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Search query parameter 'name' must not be blank");
        }
        return userRepository.findByNameContainingIgnoreCase(name.trim())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private User findUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private UserResponse mapToResponse(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getAddress(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
