package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Trabajador;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Relation(collectionRelation = "trabajadores", itemRelation = "trabajador")
public record TrabajadorResponse(
        long id,
        String email,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        Rol rol,
        boolean activo,
        LocalTime inicioTurno,
        LocalTime finTurno,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static TrabajadorResponse from(Trabajador t) {
        return new TrabajadorResponse(
                t.getId(), t.getEmail(), t.getNombre(), t.getApellido(),
                t.getTelefono(), t.getDireccion(), t.getRol(), t.isActivo(),
                t.getInicioTurno(), t.getFinTurno(), t.getCreatedAt(), t.getUpdatedAt());
    }
}
