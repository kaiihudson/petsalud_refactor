package com.duoc.petsalud_backend.dto.request;

public record MascotaRequest(
        String nombre,
        String especie,
        String raza,
        String sexo,
        String observaciones
) {
}
