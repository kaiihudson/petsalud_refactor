package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Proveedor;
import org.springframework.hateoas.server.core.Relation;

@Relation(collectionRelation = "proveedores", itemRelation = "proveedor")
public record ProveedorResponse(
        long id,
        String nombre
) {
    public static ProveedorResponse from(Proveedor p) {
        return new ProveedorResponse(p.getId(), p.getNombre());
    }
}
