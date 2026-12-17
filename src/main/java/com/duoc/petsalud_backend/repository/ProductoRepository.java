package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    List<Producto> findBySucursalId(long sucursalId);
    List<Producto> findByProveedorId(long proveedorId);
    List<Producto> findByCategoria(CategoriaProducto categoria);

    @Query("select p from Producto p where p.stock <= p.stockMinimo")
    List<Producto> findStockBajo();
}
