package com.duoc.petsalud_backend.dto;

import com.duoc.petsalud_backend.entity.Rol;

import java.time.LocalDateTime;
import java.time.LocalTime;

public record TrabajadorResponse(
        long id,
        String email,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        Rol rol,
        boolean activo,
        LocalTime inicioTurno,
        LocalTime finTurno,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
