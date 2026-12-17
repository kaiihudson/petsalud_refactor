package com.duoc.petsalud_backend.dto.request;

import java.time.LocalDate;

public record VacunaRequest(
        long citaId,
        String nombre,
        LocalDate fechaAplicacion,
        LocalDate proximaDosis
) {
}
