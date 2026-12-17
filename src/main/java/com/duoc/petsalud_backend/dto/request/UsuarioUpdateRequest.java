package com.duoc.petsalud_backend.dto.request;

public record UsuarioUpdateRequest(
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion
) {
}
