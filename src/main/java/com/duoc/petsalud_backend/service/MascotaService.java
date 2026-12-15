package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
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
    private final CitaRepository citaRepository;
    private final RegistroRepository registroRepository;
    private final Clock clock;

    public MascotaService(MascotaRepository mascotaRepository,
                          UsuarioRepository usuarioRepository,
                          CitaRepository citaRepository,
                          RegistroRepository registroRepository,
                          Clock clock) {
        this.mascotaRepository = mascotaRepository;
        this.usuarioRepository = usuarioRepository;
        this.citaRepository = citaRepository;
        this.registroRepository = registroRepository;
        this.clock = clock;
    }

    public List<Mascota> findAll() {
        return mascotaRepository.findAll();
    }

    public Mascota findById(long id) {
        return mascotaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mascota no encontrada: " + id));
    }

    public List<Mascota> findByPropietarioId(long propietarioId) {
        return mascotaRepository.findByPropietarioId(propietarioId);
    }

    @Transactional
    public Mascota save(Mascota mascota) {
        Usuario propietario = usuarioRepository.findById(mascota.getPropietario().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Propietario no encontrado: " + mascota.getPropietario().getId()));
        mascota.setPropietario(propietario);

        LocalDateTime now = LocalDateTime.now(clock);
        if (mascota.getId() == 0) {
            mascota.setCreatedAt(now);
        }
        mascota.setUpdatedAt(now);
        return mascotaRepository.save(mascota);
    }

    @Transactional
    public void deleteById(long id) {
        Mascota mascota = findById(id);
        if (!citaRepository.findByMascotaId(id).isEmpty()
                || !registroRepository.findByMascotaId(id).isEmpty()) {
            throw new IllegalStateException("No se puede eliminar la mascota: tiene citas o registros asociados");
        }
        mascotaRepository.delete(mascota);
    }
}
