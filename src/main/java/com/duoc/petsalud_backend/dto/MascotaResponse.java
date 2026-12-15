package com.duoc.petsalud_backend.dto;

import java.time.LocalDateTime;

public record MascotaResponse(
        long id,
        String nombre,
        String especie,
        String raza,
        String sexo,
        String observaciones,
        long propietarioId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
