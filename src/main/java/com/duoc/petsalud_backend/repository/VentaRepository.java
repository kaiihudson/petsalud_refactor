package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Venta;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Long> {
    List<Venta> findByClienteId(long clienteId);
    List<Venta> findByRegistroId(long registroId);

    @Query("select coalesce(sum(v.total), 0), count(v) from Venta v "
            + "where v.fecha >= :desde and v.fecha < :hasta")
    Object[] resumenPeriodo(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    @Query("select d.producto.id, d.producto.nombre, sum(d.cantidad) from DetalleVenta d "
            + "join d.venta v where v.fecha >= :desde and v.fecha < :hasta "
            + "group by d.producto.id, d.producto.nombre order by sum(d.cantidad) desc")
    List<Object[]> topProductos(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta,
                                Pageable pageable);
}
