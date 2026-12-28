package com.onlineshopping.user.service;

import com.onlineshopping.user.dto.UserRegistrationRequest;
import com.onlineshopping.user.dto.UserResponse;
import com.onlineshopping.user.dto.UserUpdateRequest;
import java.util.List;

/**
 * Service interface defining user registration and profile management operations.
 */
public interface UserService {

    UserResponse registerUser(UserRegistrationRequest request);

    List<UserResponse> getAllUsers();

    UserResponse getUserById(Long id);

    UserResponse updateUser(Long id, UserUpdateRequest request);

    void deleteUser(Long id);

    List<UserResponse> searchUsersByName(String name);
}
