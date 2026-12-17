package com.duoc.petsalud_backend.dto.response;

public record LoginResponse(
        String token,
        UsuarioResponse usuario
) {
}
