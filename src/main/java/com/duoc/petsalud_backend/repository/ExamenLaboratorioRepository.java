package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.ExamenLaboratorio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExamenLaboratorioRepository extends JpaRepository<ExamenLaboratorio, Long> {
    List<ExamenLaboratorio> findByMascotaId(long mascotaId);

    List<ExamenLaboratorio> findByMascotaPropietarioId(long propietarioId);
}
