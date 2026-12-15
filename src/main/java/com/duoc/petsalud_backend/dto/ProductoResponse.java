package com.duoc.petsalud_backend.dto;

import com.duoc.petsalud_backend.entity.CategoriaProducto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductoResponse(
        long id,
        String nombre,
        int stock,
        int stockMinimo,
        BigDecimal precio,
        String descripcion,
        CategoriaProducto categoria,
        long proveedorId,
        long sucursalId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
