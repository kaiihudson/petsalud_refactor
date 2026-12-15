package com.duoc.petsalud_backend.dto;

public record LoginResponse(
        String token,
        UsuarioResponse usuario
) {
}
