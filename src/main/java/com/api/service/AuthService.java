package com.api.service;

import com.api.dto.request.LoginRequest;
import com.api.dto.response.TokenResponse;

public interface AuthService {

    TokenResponse login(LoginRequest request);

    TokenResponse refresh(String refreshToken);

    void logout(String refreshToken);
}
