package com.duoc.petsalud_backend.dto.response;

import java.math.BigDecimal;

public record ReporteVentasResponse(
        BigDecimal total,
        long cantidad,
        BigDecimal ticketPromedio
) {
}
