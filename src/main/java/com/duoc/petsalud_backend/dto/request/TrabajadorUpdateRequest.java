package com.duoc.petsalud_backend.dto.request;

import java.time.LocalTime;

public record TrabajadorUpdateRequest(
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        LocalTime inicioTurno,
        LocalTime finTurno
) {
}
