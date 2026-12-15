package com.duoc.petsalud_backend.dto;

public record LoginRequest(
        String email,
        String password
) {
}
