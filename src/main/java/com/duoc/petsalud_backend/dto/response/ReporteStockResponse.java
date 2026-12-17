package com.duoc.petsalud_backend.dto.response;

public record ReporteStockResponse(
        long productoId,
        String nombre,
        int stock,
        int stockMinimo,
        String sucursal
) {
}
