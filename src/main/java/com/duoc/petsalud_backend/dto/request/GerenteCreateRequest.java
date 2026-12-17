package com.duoc.petsalud_backend.dto.request;

public record GerenteCreateRequest(
        String email,
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        long sucursalId
) {
}
