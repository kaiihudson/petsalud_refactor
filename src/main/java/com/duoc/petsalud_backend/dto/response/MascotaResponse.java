package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Mascota;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;

@Relation(collectionRelation = "mascotas", itemRelation = "mascota")
public record MascotaResponse(
        long id,
        String nombre,
        String especie,
        String raza,
        String sexo,
        String observaciones,
        long propietarioId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MascotaResponse from(Mascota m) {
        return new MascotaResponse(
                m.getId(), m.getNombre(), m.getEspecie(), m.getRaza(), m.getSexo(),
                m.getObservaciones(), m.getPropietario().getId(),
                m.getCreatedAt(), m.getUpdatedAt());
    }
}
