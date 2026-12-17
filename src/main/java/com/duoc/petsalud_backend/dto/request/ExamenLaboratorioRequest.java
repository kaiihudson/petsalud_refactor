package com.duoc.petsalud_backend.dto.request;

import java.time.LocalDate;

public record ExamenLaboratorioRequest(
        long citaId,
        String tipo,
        String resultado,
        LocalDate fecha
) {
}
