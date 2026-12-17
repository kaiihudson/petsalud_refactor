package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Venta;
import org.springframework.hateoas.server.core.Relation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Relation(collectionRelation = "ventas", itemRelation = "venta")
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
    public static VentaResponse from(Venta v) {
        return new VentaResponse(
                v.getId(), v.getFecha(), v.getTotal(), v.getCliente().getId(),
                v.getRegistro() != null ? v.getRegistro().getId() : null,
                v.getDetalles().stream().map(DetalleVentaResponse::from).toList(),
                v.getCreatedAt(), v.getUpdatedAt());
    }
}
