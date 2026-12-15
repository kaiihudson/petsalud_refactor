package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.Producto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoRepository extends JpaRepository<Producto, Long> {
    List<Producto> findBySucursalId(long sucursalId);
    List<Producto> findByProveedorId(long proveedorId);
    List<Producto> findByCategoria(CategoriaProducto categoria);
}
