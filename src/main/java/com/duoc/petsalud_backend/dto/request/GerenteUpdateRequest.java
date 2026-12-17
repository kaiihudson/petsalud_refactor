package com.duoc.petsalud_backend.dto.request;

public record GerenteUpdateRequest(
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        Long sucursalId
) {
}
