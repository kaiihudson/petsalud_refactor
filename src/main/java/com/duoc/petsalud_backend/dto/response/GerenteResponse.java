package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Rol;
import org.springframework.hateoas.server.core.Relation;

import java.time.LocalDateTime;

@Relation(collectionRelation = "gerentes", itemRelation = "gerente")
public record GerenteResponse(
        long id,
        String email,
        String nombre,
        String apellido,
        String telefono,
        String direccion,
        Rol rol,
        boolean activo,
        long sucursalId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static GerenteResponse from(Gerente g) {
        return new GerenteResponse(
                g.getId(), g.getEmail(), g.getNombre(), g.getApellido(),
                g.getTelefono(), g.getDireccion(), g.getRol(), g.isActivo(),
                g.getSucursal().getId(), g.getCreatedAt(), g.getUpdatedAt());
    }
}
