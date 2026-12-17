package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class MascotaService {

    private final MascotaRepository mascotaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public MascotaService(MascotaRepository mascotaRepository,
                          UsuarioRepository usuarioRepository,
                          NotificacionService notificacionService,
                          Clock clock) {
        this.mascotaRepository = mascotaRepository;
        this.usuarioRepository = usuarioRepository;
        this.notificacionService = notificacionService;
        this.clock = clock;
    }

    public List<Mascota> findAll() {
        return mascotaRepository.findAllByActivoTrue();
    }

    public Mascota findById(long id) {
        Mascota mascota = mascotaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mascota no encontrada: " + id));
        if (!mascota.isActivo()) {
            throw new ResourceNotFoundException("Mascota no encontrada: " + id);
        }
        return mascota;
    }

    public List<Mascota> findByPropietarioId(long propietarioId) {
        return mascotaRepository.findByPropietarioIdAndActivoTrue(propietarioId);
    }

    @Transactional
    public Mascota save(Mascota mascota) {
        Usuario propietario = usuarioRepository.findById(mascota.getPropietario().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Propietario no encontrado: " + mascota.getPropietario().getId()));
        mascota.setPropietario(propietario);

        LocalDateTime now = LocalDateTime.now(clock);
        boolean esNuevo = mascota.getId() == 0;
        if (esNuevo) {
            mascota.setCreatedAt(now);
        }
        mascota.setUpdatedAt(now);
        Mascota saved = mascotaRepository.save(mascota);
        if (esNuevo) {
            notificacionService.notificar(propietario, TipoNotificacion.MASCOTA_CREADA,
                    "Se registró la mascota " + mascota.getNombre());
        }
        return saved;
    }

    @Transactional
    public void deleteById(long id) {
        Mascota mascota = findById(id);
        mascota.setActivo(false);
        mascota.setUpdatedAt(LocalDateTime.now(clock));
        mascotaRepository.save(mascota);
    }
}
