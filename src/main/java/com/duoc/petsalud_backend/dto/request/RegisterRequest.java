package com.duoc.petsalud_backend.dto.request;

public record RegisterRequest(
        String email,
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion
) {
}
