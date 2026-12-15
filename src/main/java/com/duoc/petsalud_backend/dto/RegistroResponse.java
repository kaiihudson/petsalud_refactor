package com.duoc.petsalud_backend.dto;

public record RegistroResponse(
        long id,
        String diagnostico,
        String prognosis,
        long citaId,
        long mascotaId,
        long trabajadorId
) {
}
