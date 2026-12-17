package com.duoc.petsalud_backend.dto.request;

import com.duoc.petsalud_backend.entity.ServiceType;

import java.time.LocalDateTime;

public record CitaUpdateRequest(
        String motivo,
        LocalDateTime horario,
        ServiceType tipoServicio,
        long mascotaId,
        long trabajadorId
) {
}
