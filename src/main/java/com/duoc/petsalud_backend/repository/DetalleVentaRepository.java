package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.DetalleVenta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DetalleVentaRepository extends JpaRepository<DetalleVenta, Long> {
    List<DetalleVenta> findByVentaId(long ventaId);
    List<DetalleVenta> findByProductoId(long productoId);
}
