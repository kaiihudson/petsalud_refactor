package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Gerente;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GerenteRepository extends JpaRepository<Gerente, Long> {
    List<Gerente> findBySucursalId(long sucursalId);
    List<Gerente> findBySucursalIdAndActivoTrue(long sucursalId);
}
