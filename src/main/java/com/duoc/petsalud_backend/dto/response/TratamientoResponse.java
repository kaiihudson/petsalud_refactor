package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Tratamiento;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Relation(collectionRelation = "tratamientos", itemRelation = "tratamiento")
public record TratamientoResponse(
        long id,
        String descripcion,
        LocalDate fechaInicio,
        LocalDate fechaFin,
        long mascotaId,
        long citaId,
        LocalDateTime createdAt
) {
    public static TratamientoResponse from(Tratamiento t) {
        return new TratamientoResponse(
                t.getId(), t.getDescripcion(), t.getFechaInicio(), t.getFechaFin(),
                t.getMascota().getId(), t.getCita().getId(), t.getCreatedAt());
    }
}
