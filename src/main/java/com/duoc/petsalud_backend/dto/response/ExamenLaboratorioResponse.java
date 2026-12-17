package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.ExamenLaboratorio;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Relation(collectionRelation = "examenes", itemRelation = "examen")
public record ExamenLaboratorioResponse(
        long id,
        String tipo,
        String resultado,
        LocalDate fecha,
        long mascotaId,
        long citaId,
        LocalDateTime createdAt
) {
    public static ExamenLaboratorioResponse from(ExamenLaboratorio e) {
        return new ExamenLaboratorioResponse(
                e.getId(), e.getTipo(), e.getResultado(), e.getFecha(),
                e.getMascota().getId(), e.getCita().getId(), e.getCreatedAt());
    }
}
