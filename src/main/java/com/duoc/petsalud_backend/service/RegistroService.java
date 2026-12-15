package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.TrabajadorRepository;
import com.duoc.petsalud_backend.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class RegistroService {

    private final RegistroRepository registroRepository;
    private final CitaRepository citaRepository;
    private final MascotaRepository mascotaRepository;
    private final TrabajadorRepository trabajadorRepository;
    private final VentaRepository ventaRepository;

    public RegistroService(RegistroRepository registroRepository,
                           CitaRepository citaRepository,
                           MascotaRepository mascotaRepository,
                           TrabajadorRepository trabajadorRepository,
                           VentaRepository ventaRepository) {
        this.registroRepository = registroRepository;
        this.citaRepository = citaRepository;
        this.mascotaRepository = mascotaRepository;
        this.trabajadorRepository = trabajadorRepository;
        this.ventaRepository = ventaRepository;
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

    public List<Registro> findByTrabajadorId(long trabajadorId) {
        return registroRepository.findByTrabajadorId(trabajadorId);
    }

    @Transactional
    public Registro save(Registro registro) {
        Cita cita = citaRepository.findById(registro.getCita().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cita no encontrada: " + registro.getCita().getId()));
        Mascota mascota = mascotaRepository.findById(registro.getMascota().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Mascota no encontrada: " + registro.getMascota().getId()));
        Trabajador trabajador = trabajadorRepository.findById(registro.getTrabajador().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Trabajador no encontrado: " + registro.getTrabajador().getId()));
        registro.setCita(cita);
        registro.setMascota(mascota);
        registro.setTrabajador(trabajador);
        return registroRepository.save(registro);
    }

    @Transactional
    public void deleteById(long id) {
        Registro registro = findById(id);
        if (!ventaRepository.findByRegistroId(id).isEmpty()) {
            throw new IllegalStateException("No se puede eliminar el registro: tiene ventas asociadas");
        }
        registroRepository.delete(registro);
    }
}
