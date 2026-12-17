package com.duoc.petsalud_backend.dto.request;

import com.duoc.petsalud_backend.entity.CategoriaProducto;

import java.math.BigDecimal;

public record ProductoRequest(
        String nombre,
        int stock,
        int stockMinimo,
        BigDecimal precio,
        String descripcion,
        CategoriaProducto categoria,
        long proveedorId,
        long sucursalId
) {
}
