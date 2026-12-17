package com.duoc.petsalud_backend.dto.response;

public record ReporteProductoTopResponse(
        long productoId,
        String nombre,
        long cantidad
) {
}
