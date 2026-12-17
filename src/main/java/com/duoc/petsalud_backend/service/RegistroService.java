package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class RegistroService {

    private static final int DIAS_ANTICIPACION = 7;

    private final RegistroRepository registroRepository;
    private final CitaRepository citaRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public RegistroService(RegistroRepository registroRepository, CitaRepository citaRepository,
                           NotificacionService notificacionService, Clock clock) {
        this.registroRepository = registroRepository;
        this.citaRepository = citaRepository;
        this.notificacionService = notificacionService;
        this.clock = clock;
    }

    public List<Registro> findAll() {
        return registroRepository.findAll();
    }

    public Registro findById(long id) {
        return registroRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Registro no encontrado: " + id));
    }

    public Optional<Registro> findByCitaId(long citaId) {
        return registroRepository.findByCitaId(citaId);
    }

    public List<Registro> findByMascotaId(long mascotaId) {
        return registroRepository.findByMascotaId(mascotaId);
    }

    public List<Registro> findByMascotaPropietarioId(long propietarioId) {
        return registroRepository.findByMascotaPropietarioId(propietarioId);
    }

    public List<Registro> findByTrabajadorId(long trabajadorId) {
        return registroRepository.findByTrabajadorId(trabajadorId);
    }

    @Transactional
    public Registro save(Registro registro) {
        if (registro.getId() == 0) {
            Cita cita = citaRepository.findById(registro.getCita().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada: " + registro.getCita().getId()));
            if (cita.getEstado() != EstadoCita.CONFIRMADA) {
                throw new IllegalStateException(
                        "Solo se puede crear un registro para una cita CONFIRMADA (estado actual: " + cita.getEstado() + ")");
            }
            registro.setCita(cita);
            registro.setMascota(cita.getMascota());
            registro.setTrabajador(cita.getTrabajador());
        }
        return registroRepository.save(registro);
    }

    @Transactional
    public void recordarControlesProximos(Usuario propietario) {
        LocalDate hoy = LocalDate.now(clock);
        LocalDate limite = hoy.plusDays(DIAS_ANTICIPACION);
        List<Registro> proximos = registroRepository.findByMascotaPropietarioId(propietario.getId()).stream()
                .filter(r -> r.getProximaConsulta() != null)
                .filter(r -> !r.getProximaConsulta().isBefore(hoy)
                        && !r.getProximaConsulta().isAfter(limite))
                .toList();
        for (Registro r : proximos) {
            String fragmento = "registro #" + r.getId();
            if (notificacionService.yaNotificado(propietario.getId(), TipoNotificacion.CONTROL_MEDICO, fragmento)) {
                continue;
            }
            notificacionService.notificar(propietario, TipoNotificacion.CONTROL_MEDICO,
                    "Recordatorio: control médico de " + r.getMascota().getNombre()
                            + " el " + r.getProximaConsulta());
        }
    }
}
