package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class CitaService {

    private static final long DURACION_CITA_MINUTOS = 30;

    private static final Map<EstadoCita, Set<EstadoCita>> TRANSICIONES = Map.of(
            EstadoCita.AGENDADA, Set.of(EstadoCita.CONFIRMADA, EstadoCita.CANCELADA),
            EstadoCita.CONFIRMADA, Set.of(EstadoCita.COMPLETADA, EstadoCita.CANCELADA, EstadoCita.NO_ASISTIO)
    );

    private static final Set<EstadoCita> ESTADOS_NO_BLOQUEANTES = Set.of(EstadoCita.CANCELADA);

    private final CitaRepository citaRepository;
    private final MascotaRepository mascotaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final RegistroRepository registroRepository;
    private final Clock clock;

    public CitaService(CitaRepository citaRepository,
                       MascotaRepository mascotaRepository,
                       TrabajadorRepository trabajadorRepository,
                       RegistroRepository registroRepository,
                       Clock clock) {
        this.citaRepository = citaRepository;
        this.mascotaRepository = mascotaRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.registroRepository = registroRepository;
        this.clock = clock;
    }

    public List<Cita> findAll() {
        return citaRepository.findAll();
    }

    public Cita findById(long id) {
        return citaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada: " + id));
    }

    public List<Cita> findByMascotaId(long mascotaId) {
        return citaRepository.findByMascotaId(mascotaId);
    }

    public List<Cita> findByTrabajadorId(long trabajadorId) {
        return citaRepository.findByTrabajadorId(trabajadorId);
    }

    public List<Cita> findByEstado(EstadoCita estado) {
        return citaRepository.findByEstado(estado);
    }

    public List<Cita> findByHorarioBetween(LocalDateTime inicio, LocalDateTime fin) {
        return citaRepository.findByHorarioBetween(inicio, fin);
    }

    @Transactional
    public Cita save(Cita cita) {
        Mascota mascota = mascotaRepository.findById(cita.getMascota().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Mascota no encontrada: " + cita.getMascota().getId()));
        Trabajador trabajador = trabajadorRepository.findById(cita.getTrabajador().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Trabajador no encontrado: " + cita.getTrabajador().getId()));
        cita.setMascota(mascota);
        cita.setTrabajador(trabajador);

        validarReferenciasActivas(mascota, trabajador);
        validarHorarioNoPasado(cita);
        validarSinConflicto(cita);

        LocalDateTime now = LocalDateTime.now(clock);
        if (cita.getId() == 0) {
            cita.setCreatedAt(now);
        }
        cita.setUpdatedAt(now);
        return citaRepository.save(cita);
    }

    @Transactional
    public Cita cambiarEstado(long id, EstadoCita nuevoEstado) {
        Cita cita = findById(id);
        EstadoCita actual = cita.getEstado();
        Set<EstadoCita> permitidos = TRANSICIONES.getOrDefault(actual, Set.of());
        if (!permitidos.contains(nuevoEstado)) {
            throw new IllegalStateException("Transición de estado no permitida: " + actual + " → " + nuevoEstado);
        }
        cita.setEstado(nuevoEstado);
        cita.setUpdatedAt(LocalDateTime.now(clock));
        return citaRepository.save(cita);
    }

    @Transactional
    public void deleteById(long id) {
        Cita cita = findById(id);
        if (registroRepository.findByCitaId(id).isPresent()) {
            throw new IllegalStateException("No se puede eliminar la cita: tiene un registro asociado");
        }
        citaRepository.delete(cita);
    }

    private void validarReferenciasActivas(Mascota mascota, Trabajador trabajador) {
        if (!trabajador.isActivo()) {
            throw new IllegalStateException("El trabajador está inactivo: " + trabajador.getId());
        }
        if (mascota.getPropietario() == null || !mascota.getPropietario().isActivo()) {
            throw new IllegalStateException("El propietario de la mascota está inactivo");
        }
    }

    private void validarHorarioNoPasado(Cita cita) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (cita.getHorario() == null || cita.getHorario().isBefore(ahora)) {
            throw new IllegalArgumentException("El horario de la cita no puede ser en el pasado");
        }
    }

    private void validarSinConflicto(Cita cita) {
        LocalDateTime inicio = cita.getHorario();
        LocalDateTime fin = inicio.plusMinutes(DURACION_CITA_MINUTOS);
        boolean conflicto = citaRepository.findByTrabajadorId(cita.getTrabajador().getId()).stream()
                .filter(otra -> otra.getId() != cita.getId())
                .filter(otra -> !ESTADOS_NO_BLOQUEANTES.contains(otra.getEstado()))
                .anyMatch(otra -> {
                    LocalDateTime otroFin = otra.getHorario().plusMinutes(DURACION_CITA_MINUTOS);
                    return inicio.isBefore(otroFin) && fin.isAfter(otra.getHorario());
                });
        if (conflicto) {
            throw new IllegalStateException("El trabajador ya tiene una cita en ese horario");
        }
    }
}
