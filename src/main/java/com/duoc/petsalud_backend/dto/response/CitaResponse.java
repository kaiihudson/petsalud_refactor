package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.ServiceType;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;

@Relation(collectionRelation = "citas", itemRelation = "cita")
public record CitaResponse(
        long id,
        String motivo,
        LocalDateTime horario,
        ServiceType tipoServicio,
        EstadoCita estado,
        long mascotaId,
        long trabajadorId,
        Long registroId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static CitaResponse from(Cita c) {
        return new CitaResponse(
                c.getId(), c.getMotivo(), c.getHorario(), c.getTipo_servicio(), c.getEstado(),
                c.getMascota().getId(), c.getTrabajador().getId(),
                c.getRegistro() != null ? c.getRegistro().getId() : null,
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
