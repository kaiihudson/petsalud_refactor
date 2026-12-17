package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.DetalleVenta;
import org.springframework.hateoas.server.core.Relation;

import java.math.BigDecimal;

@Relation(collectionRelation = "detallesVenta", itemRelation = "detalleVenta")
public record DetalleVentaResponse(
        long id,
        int cantidad,
        BigDecimal precioUnitario,
        long productoId
) {
    public static DetalleVentaResponse from(DetalleVenta d) {
        return new DetalleVentaResponse(
                d.getId(), d.getCantidad(), d.getPrecioUnitario(), d.getProducto().getId());
    }
}
