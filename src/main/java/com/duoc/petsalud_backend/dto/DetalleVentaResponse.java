package com.duoc.petsalud_backend.dto;

import java.math.BigDecimal;

public record DetalleVentaResponse(
        long id,
        long productoId,
        int cantidad,
        BigDecimal precioUnitario
) {
}
