package com.duoc.petsalud_backend.dto.request;

import java.time.LocalDate;

public record RegistroRequest(
        long citaId,
        String diagnostico,
        String prognosis,
        LocalDate proximaConsulta
) {
}
