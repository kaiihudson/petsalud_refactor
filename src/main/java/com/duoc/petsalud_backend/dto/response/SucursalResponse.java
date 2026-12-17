package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Sucursal;
import org.springframework.hateoas.server.core.Relation;

@Relation(collectionRelation = "sucursales", itemRelation = "sucursal")
public record SucursalResponse(
        long id,
        String direccion
) {
    public static SucursalResponse from(Sucursal s) {
        return new SucursalResponse(s.getId(), s.getDireccion());
    }
}
