package com.duoc.petsalud_backend.dto.request;

import com.duoc.petsalud_backend.entity.Rol;

import java.time.LocalTime;

public record TrabajadorCreateRequest(
        String email,
        Rol rol,
        String password,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        LocalTime inicioTurno,
        LocalTime finTurno
) {
}
