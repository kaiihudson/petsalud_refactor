package com.duoc.petsalud_backend.dto;

import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.ServiceType;

import java.time.LocalDateTime;

public record CitaResponse(
        long id,
        String motivo,
        LocalDateTime horario,
        ServiceType tipoServicio,
        EstadoCita estado,
        long mascotaId,
        long trabajadorId,
        Long registroId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
