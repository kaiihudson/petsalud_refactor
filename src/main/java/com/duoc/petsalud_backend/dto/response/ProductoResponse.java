package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.Producto;
import org.springframework.hateoas.server.core.Relation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Relation(collectionRelation = "productos", itemRelation = "producto")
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
    public static ProductoResponse from(Producto p) {
        return new ProductoResponse(
                p.getId(), p.getNombre(), p.getStock(), p.getStockMinimo(), p.getPrecio(),
                p.getDescripcion(), p.getCategoria(),
                p.getProveedor().getId(), p.getSucursal().getId(),
                p.getCreatedAt(), p.getUpdatedAt());
    }
}
