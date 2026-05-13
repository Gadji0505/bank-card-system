package com.bank.card.service;

import com.bank.card.dto.response.UserResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface UserService {
    Page<UserResponse> getAllUsers(Pageable pageable);
    UserResponse getUserById(Long id);
    UserResponse enableUser(Long id);
    UserResponse disableUser(Long id);
    void deleteUser(Long id);
}