package com.duoc.petsalud_backend.repository;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface CitaRepository extends JpaRepository<Cita, Long> {
    List<Cita> findByMascotaId(long mascotaId);
    List<Cita> findByMascotaPropietarioId(long propietarioId);
    List<Cita> findByTrabajadorId(long trabajadorId);
    List<Cita> findByEstado(EstadoCita estado);
    List<Cita> findByHorarioBetween(LocalDateTime inicio, LocalDateTime fin);
}
