package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Registro;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RegistroRepository extends JpaRepository<Registro, Long> {
    Optional<Registro> findByCitaId(long citaId);
    List<Registro> findByMascotaId(long mascotaId);
    List<Registro> findByMascotaPropietarioId(long propietarioId);
    List<Registro> findByTrabajadorId(long trabajadorId);

    List<Registro> findByProximaConsultaBetween(java.time.LocalDate desde, java.time.LocalDate hasta);
}
