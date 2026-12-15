package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Venta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VentaRepository extends JpaRepository<Venta, Long> {
    List<Venta> findByClienteId(long clienteId);
    List<Venta> findByRegistroId(long registroId);
}
