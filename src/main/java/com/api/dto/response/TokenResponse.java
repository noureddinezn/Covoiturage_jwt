package com.api.dto.response;

public record TokenResponse(String accessToken, String refreshToken, String tokenType) {}
