package com.duoc.petsalud_backend.dto;

import com.duoc.petsalud_backend.entity.Rol;

import java.time.LocalDateTime;

public record GerenteResponse(
        long id,
        String email,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        Rol rol,
        boolean activo,
        long sucursalId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
