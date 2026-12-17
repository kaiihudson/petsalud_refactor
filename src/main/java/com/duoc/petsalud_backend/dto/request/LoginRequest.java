package com.duoc.petsalud_backend.dto.request;

public record LoginRequest(
        String email,
        String password
) {
}
