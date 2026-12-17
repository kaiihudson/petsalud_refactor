package com.duoc.petsalud_backend.dto.request;

import java.math.BigDecimal;

public record DetalleVentaRequest(
        long productoId,
        int cantidad,
        BigDecimal precioUnitario
) {
}
