package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Registro;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDate;

@Relation(collectionRelation = "registros", itemRelation = "registro")
public record RegistroResponse(
        long id,
        String diagnostico,
        String prognosis,
        LocalDate proximaConsulta,
        long citaId,
        long mascotaId,
        long trabajadorId
) {
    public static RegistroResponse from(Registro r) {
        return new RegistroResponse(
                r.getId(), r.getDiagnostico(), r.getPrognosis(), r.getProximaConsulta(),
                r.getCita().getId(), r.getMascota().getId(), r.getTrabajador().getId());
    }
}
