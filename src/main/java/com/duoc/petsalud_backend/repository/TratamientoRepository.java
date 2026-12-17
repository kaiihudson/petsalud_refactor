package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Tratamiento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TratamientoRepository extends JpaRepository<Tratamiento, Long> {
    List<Tratamiento> findByMascotaId(long mascotaId);

    List<Tratamiento> findByMascotaPropietarioId(long propietarioId);
}
