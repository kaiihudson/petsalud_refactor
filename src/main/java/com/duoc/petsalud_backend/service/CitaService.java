package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.exception.StaffNotValidForServiceTypeException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.TrabajadorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CitaService {

    private static final long DURACION_CITA_MINUTOS = 30;

    private static final Map<EstadoCita, Set<EstadoCita>> TRANSICIONES = Map.of(
            EstadoCita.AGENDADA, Set.of(EstadoCita.CONFIRMADA, EstadoCita.CANCELADA),
            EstadoCita.CONFIRMADA, Set.of(EstadoCita.COMPLETADA, EstadoCita.CANCELADA, EstadoCita.NO_ASISTIO)
    );

    private static final Set<EstadoCita> ESTADOS_NO_BLOQUEANTES = Set.of(EstadoCita.CANCELADA);

    private static final Map<ServiceType, Set<Rol>> ROLES_POR_TIPO = Map.of(
            ServiceType.CONSULTA, Set.of(Rol.VETERINARIO, Rol.VET_TECNICO),
            ServiceType.TRATAMIENTO, Set.of(Rol.VETERINARIO, Rol.VET_TECNICO),
            ServiceType.PROCESO_QUIRURJICO, Set.of(Rol.VETERINARIO),
            ServiceType.CUIDADO_ESTETICO, Set.of(Rol.PELUQUERO),
            ServiceType.PELUQUERIA, Set.of(Rol.PELUQUERO),
            ServiceType.BANO, Set.of(Rol.PELUQUERO),
            ServiceType.GUARDERIA, Set.of(Rol.ATENCION_CLIENTE),
            ServiceType.ENTRENAMIENTO, Set.of(Rol.ATENCION_CLIENTE)
    );

    private final CitaRepository citaRepository;
    private final MascotaRepository mascotaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public CitaService(CitaRepository citaRepository,
                       MascotaRepository mascotaRepository,
                       TrabajadorRepository trabajadorRepository,
                       NotificacionService notificacionService,
                       Clock clock) {
        this.citaRepository = citaRepository;
        this.mascotaRepository = mascotaRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.notificacionService = notificacionService;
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

    public List<Cita> findByMascotaPropietarioId(long propietarioId) {
        return citaRepository.findByMascotaPropietarioId(propietarioId);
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

    public List<Trabajador> findDisponibles(ServiceType tipo, LocalDateTime horario) {
        Set<Rol> rolesValidos = tipo == null ? null : ROLES_POR_TIPO.get(tipo);
        if (rolesValidos == null) {
            throw new IllegalArgumentException("Tipo de servicio desconocido: " + tipo);
        }
        LocalDateTime fin = horario.plusMinutes(DURACION_CITA_MINUTOS);
        Set<Long> ocupados = citaRepository
                .findByHorarioBetween(horario.minusMinutes(DURACION_CITA_MINUTOS), fin).stream()
                .filter(c -> !ESTADOS_NO_BLOQUEANTES.contains(c.getEstado()))
                .filter(c -> {
                    LocalDateTime otroFin = c.getHorario().plusMinutes(DURACION_CITA_MINUTOS);
                    return horario.isBefore(otroFin) && fin.isAfter(c.getHorario());
                })
                .map(c -> c.getTrabajador().getId())
                .collect(Collectors.toSet());
        return trabajadorRepository.findAll().stream()
                .filter(t -> t.isActivo() && rolesValidos.contains(t.getRol()))
                .filter(t -> !ocupados.contains(t.getId()))
                .filter(t -> horarioDentroDeTurno(horario, t))
                .toList();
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
        validarRolParaTipoServicio(trabajador, cita.getTipo_servicio());
        validarHorarioNoPasado(cita);
        validarHorarioEnTurno(cita, trabajador);
        validarSinConflicto(cita);

        LocalDateTime now = LocalDateTime.now(clock);
        boolean esNueva = cita.getId() == 0;
        if (esNueva) {
            cita.setCreatedAt(now);
        }
        cita.setUpdatedAt(now);
        Cita saved = citaRepository.save(cita);
        if (esNueva) {
            notificacionService.notificar(mascota.getPropietario(), TipoNotificacion.CITA_AGENDADA,
                    "Se agendó una cita para " + mascota.getNombre() + " el " + cita.getHorario());
        }
        return saved;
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
        Cita saved = citaRepository.save(cita);
        TipoNotificacion tipo = switch (nuevoEstado) {
            case CONFIRMADA -> TipoNotificacion.CITA_CONFIRMADA;
            case NO_ASISTIO -> TipoNotificacion.CITA_NO_ASISTIO;
            default -> null;
        };
        if (tipo != null) {
            notificacionService.notificar(cita.getMascota().getPropietario(), tipo,
                    "La cita de " + cita.getMascota().getNombre() + " fue "
                            + (nuevoEstado == EstadoCita.CONFIRMADA ? "confirmada" : "marcada como no asistida"));
        }
        return saved;
    }

    @Transactional
    public void recordarCitasProximas(Usuario propietario) {
        LocalDateTime ahora = LocalDateTime.now(clock);
        List<Cita> proximas = citaRepository.findByMascotaPropietarioId(propietario.getId()).stream()
                .filter(c -> c.getEstado() == EstadoCita.AGENDADA || c.getEstado() == EstadoCita.CONFIRMADA)
                .filter(c -> !c.getHorario().isBefore(ahora) && c.getHorario().isBefore(ahora.plusHours(24)))
                .toList();
        for (Cita cita : proximas) {
            String marcador = "cita #" + cita.getId();
            if (notificacionService.yaNotificado(propietario.getId(), TipoNotificacion.CITA_RECORDATORIO, marcador)) {
                continue;
            }
            notificacionService.notificar(propietario, TipoNotificacion.CITA_RECORDATORIO,
                    "Recordatorio: " + marcador + " de " + cita.getMascota().getNombre()
                            + " el " + cita.getHorario());
        }
    }

    @Transactional
    public Cita cancelar(long id) {
        Cita cita = findById(id);
        if (cita.getEstado() != EstadoCita.AGENDADA && cita.getEstado() != EstadoCita.CONFIRMADA) {
            throw new IllegalStateException(
                    "Solo se pueden cancelar citas agendadas o confirmadas (estado actual: " + cita.getEstado() + ")");
        }
        return cambiarEstado(id, EstadoCita.CANCELADA);
    }

    private void validarReferenciasActivas(Mascota mascota, Trabajador trabajador) {
        if (!mascota.isActivo()) {
            throw new IllegalStateException("La mascota está inactiva: " + mascota.getId());
        }
        if (!trabajador.isActivo()) {
            throw new IllegalStateException("El trabajador está inactivo: " + trabajador.getId());
        }
        if (mascota.getPropietario() == null || !mascota.getPropietario().isActivo()) {
            throw new IllegalStateException("El propietario de la mascota está inactivo");
        }
    }

    private void validarRolParaTipoServicio(Trabajador trabajador, ServiceType tipo) {
        Set<Rol> rolesValidos = tipo == null ? null : ROLES_POR_TIPO.get(tipo);
        if (rolesValidos == null || !rolesValidos.contains(trabajador.getRol())) {
            throw new StaffNotValidForServiceTypeException(
                    "El trabajador con rol " + trabajador.getRol() + " no puede atender el tipo de servicio " + tipo);
        }
    }

    private void validarHorarioEnTurno(Cita cita, Trabajador trabajador) {
        if (!horarioDentroDeTurno(cita.getHorario(), trabajador)) {
            throw new IllegalArgumentException(
                    "La cita está fuera del turno del trabajador (" + trabajador.getInicioTurno()
                            + "-" + trabajador.getFinTurno() + ")");
        }
    }

    private boolean horarioDentroDeTurno(LocalDateTime horario, Trabajador trabajador) {
        LocalTime inicio = trabajador.getInicioTurno();
        LocalTime fin = trabajador.getFinTurno();
        if (inicio == null || fin == null) {
            return true;
        }
        LocalTime horaCita = horario.toLocalTime();
        LocalTime finCita = horaCita.plusMinutes(DURACION_CITA_MINUTOS);
        if (fin.isAfter(inicio)) {
            return !horaCita.isBefore(inicio) && !finCita.isAfter(fin);
        }
        return !horaCita.isBefore(inicio) || !finCita.isAfter(fin);
    }

    private void validarHorarioNoPasado(Cita cita) {
        if (cita.getHorario() == null) {
            throw new IllegalArgumentException("El horario de la cita es obligatorio");
        }
        if (cita.getHorario().isBefore(LocalDateTime.now(clock))) {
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
