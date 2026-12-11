package com.acadledger.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record UserInfo(
            Long id,
            String email,
            String fullName,
            String role,
            String departmentCode,
            Long studentId
    ) {}

    public record LoginResponse(
            String accessToken,
            String tokenType,
            long expiresInMs,
            UserInfo user
    ) {}
}
