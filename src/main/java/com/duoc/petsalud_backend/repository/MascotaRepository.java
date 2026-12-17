package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Mascota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MascotaRepository extends JpaRepository<Mascota, Long> {
    List<Mascota> findAllByActivoTrue();

    List<Mascota> findByPropietarioIdAndActivoTrue(long propietarioId);
}
