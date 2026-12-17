package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Vacuna;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.VacunaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class VacunaService {

    private static final int DIAS_ANTICIPACION = 7;

    private final VacunaRepository vacunaRepository;
    private final CitaRepository citaRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public VacunaService(VacunaRepository vacunaRepository, CitaRepository citaRepository,
                         NotificacionService notificacionService, Clock clock) {
        this.vacunaRepository = vacunaRepository;
        this.citaRepository = citaRepository;
        this.notificacionService = notificacionService;
        this.clock = clock;
    }

    public List<Vacuna> findAll() {
        return vacunaRepository.findAll();
    }

    public Vacuna findById(long id) {
        return vacunaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Vacuna no encontrada: " + id));
    }

    public List<Vacuna> findByMascotaId(long mascotaId) {
        return vacunaRepository.findByMascotaId(mascotaId);
    }

    public List<Vacuna> findByMascotaPropietarioId(long propietarioId) {
        return vacunaRepository.findByMascotaPropietarioId(propietarioId);
    }

    @Transactional
    public Vacuna save(Vacuna vacuna) {
        Cita cita = citaRepository.findById(vacuna.getCita().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada: " + vacuna.getCita().getId()));
        vacuna.setCita(cita);
        if (vacuna.getId() == 0) {
            vacuna.setMascota(cita.getMascota());
            vacuna.setCreatedAt(LocalDateTime.now(clock));
        }
        return vacunaRepository.save(vacuna);
    }

    @Transactional
    public void recordarVacunasProximas(Usuario propietario) {
        LocalDate hoy = LocalDate.now(clock);
        List<Vacuna> proximas = vacunaRepository.findByMascotaPropietarioId(propietario.getId()).stream()
                .filter(v -> v.getProximaDosis() != null)
                .filter(v -> !v.getProximaDosis().isBefore(hoy)
                        && !v.getProximaDosis().isAfter(hoy.plusDays(DIAS_ANTICIPACION)))
                .toList();
        for (Vacuna vacuna : proximas) {
            String marcador = "vacuna #" + vacuna.getId();
            if (notificacionService.yaNotificado(propietario.getId(), TipoNotificacion.VACUNA_RECORDATORIO, marcador)) {
                continue;
            }
            notificacionService.notificar(propietario, TipoNotificacion.VACUNA_RECORDATORIO,
                    "Recordatorio: " + marcador + " (" + vacuna.getNombre() + ") de "
                            + vacuna.getMascota().getNombre() + " el " + vacuna.getProximaDosis());
        }
    }
}
