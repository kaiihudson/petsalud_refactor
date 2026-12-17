package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Vacuna;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VacunaRepository extends JpaRepository<Vacuna, Long> {
    List<Vacuna> findByMascotaId(long mascotaId);

    List<Vacuna> findByMascotaPropietarioId(long propietarioId);

    List<Vacuna> findByProximaDosisBetween(java.time.LocalDate desde, java.time.LocalDate hasta);
}
