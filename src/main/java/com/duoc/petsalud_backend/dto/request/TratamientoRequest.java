package com.duoc.petsalud_backend.dto.request;

import java.time.LocalDate;

public record TratamientoRequest(
        long citaId,
        String descripcion,
        LocalDate fechaInicio,
        LocalDate fechaFin
) {
}
