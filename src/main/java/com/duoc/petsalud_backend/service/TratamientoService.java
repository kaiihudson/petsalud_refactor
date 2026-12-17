package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Tratamiento;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.TratamientoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TratamientoService {

    private final TratamientoRepository tratamientoRepository;
    private final CitaRepository citaRepository;
    private final Clock clock;

    public TratamientoService(TratamientoRepository tratamientoRepository, CitaRepository citaRepository,
                              Clock clock) {
        this.tratamientoRepository = tratamientoRepository;
        this.citaRepository = citaRepository;
        this.clock = clock;
    }

    public List<Tratamiento> findAll() {
        return tratamientoRepository.findAll();
    }

    public Tratamiento findById(long id) {
        return tratamientoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tratamiento no encontrado: " + id));
    }

    public List<Tratamiento> findByMascotaId(long mascotaId) {
        return tratamientoRepository.findByMascotaId(mascotaId);
    }

    public List<Tratamiento> findByMascotaPropietarioId(long propietarioId) {
        return tratamientoRepository.findByMascotaPropietarioId(propietarioId);
    }

    @Transactional
    public Tratamiento save(Tratamiento tratamiento) {
        Cita cita = citaRepository.findById(tratamiento.getCita().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada: " + tratamiento.getCita().getId()));
        tratamiento.setCita(cita);
        if (tratamiento.getId() == 0) {
            tratamiento.setMascota(cita.getMascota());
            tratamiento.setCreatedAt(LocalDateTime.now(clock));
        }
        return tratamientoRepository.save(tratamiento);
    }
}
