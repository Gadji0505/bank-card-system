package com.bank.card.service;

import com.bank.card.dto.request.LoginRequest;
import com.bank.card.dto.request.RegisterRequest;
import com.bank.card.dto.response.AuthResponse;

public interface AuthService {
    AuthResponse login(LoginRequest request);
    AuthResponse register(RegisterRequest request);
}