package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.ExamenLaboratorio;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.ExamenLaboratorioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ExamenLaboratorioService {

    private final ExamenLaboratorioRepository examenRepository;
    private final CitaRepository citaRepository;
    private final Clock clock;

    public ExamenLaboratorioService(ExamenLaboratorioRepository examenRepository, CitaRepository citaRepository,
                                    Clock clock) {
        this.examenRepository = examenRepository;
        this.citaRepository = citaRepository;
        this.clock = clock;
    }

    public List<ExamenLaboratorio> findAll() {
        return examenRepository.findAll();
    }

    public ExamenLaboratorio findById(long id) {
        return examenRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Examen no encontrado: " + id));
    }

    public List<ExamenLaboratorio> findByMascotaId(long mascotaId) {
        return examenRepository.findByMascotaId(mascotaId);
    }

    public List<ExamenLaboratorio> findByMascotaPropietarioId(long propietarioId) {
        return examenRepository.findByMascotaPropietarioId(propietarioId);
    }

    @Transactional
    public ExamenLaboratorio save(ExamenLaboratorio examen) {
        Cita cita = citaRepository.findById(examen.getCita().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada: " + examen.getCita().getId()));
        examen.setCita(cita);
        if (examen.getId() == 0) {
            examen.setMascota(cita.getMascota());
            examen.setCreatedAt(LocalDateTime.now(clock));
        }
        return examenRepository.save(examen);
    }
}
