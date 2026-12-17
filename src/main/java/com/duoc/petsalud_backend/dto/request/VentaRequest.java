package com.duoc.petsalud_backend.dto.request;

import java.util.List;

public record VentaRequest(
        long clienteId,
        Long registroId,
        List<DetalleVentaRequest> detalles
) {
}
