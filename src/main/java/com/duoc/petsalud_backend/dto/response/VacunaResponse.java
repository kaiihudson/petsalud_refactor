package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Vacuna;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Relation(collectionRelation = "vacunas", itemRelation = "vacuna")
public record VacunaResponse(
        long id,
        String nombre,
        LocalDate fechaAplicacion,
        LocalDate proximaDosis,
        long mascotaId,
        long citaId,
        LocalDateTime createdAt
) {
    public static VacunaResponse from(Vacuna v) {
        return new VacunaResponse(
                v.getId(), v.getNombre(), v.getFechaAplicacion(), v.getProximaDosis(),
                v.getMascota().getId(), v.getCita().getId(), v.getCreatedAt());
    }
}
