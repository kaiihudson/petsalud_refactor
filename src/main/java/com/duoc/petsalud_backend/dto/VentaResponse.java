package com.duoc.petsalud_backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record VentaResponse(
        long id,
        LocalDateTime fecha,
        BigDecimal total,
        long clienteId,
        Long registroId,
        List<DetalleVentaResponse> detalles,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
