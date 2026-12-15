package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.TrabajadorRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class TrabajadorService {

    private static final Set<Rol> ROLES_TRABAJADOR = Set.of(
            Rol.VETERINARIO, Rol.VET_TECNICO, Rol.RECEPCIONISTA,
            Rol.INVENTARIO, Rol.PELUQUERO, Rol.ATENCION_CLIENTE);

    private final TrabajadorRepository trabajadorRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public TrabajadorService(TrabajadorRepository trabajadorRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.trabajadorRepository = trabajadorRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public List<Trabajador> findAll() {
        return trabajadorRepository.findAll();
    }

    public Trabajador findById(long id) {
        return trabajadorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Trabajador no encontrado: " + id));
    }

    @Transactional
    public Trabajador save(Trabajador trabajador) {
        if (!ROLES_TRABAJADOR.contains(trabajador.getRol())) {
            throw new IllegalArgumentException("Rol no válido para trabajador: " + trabajador.getRol());
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (trabajador.getId() == 0) {
            if (trabajador.getPassword() == null || trabajador.getPassword().isBlank()) {
                throw new IllegalArgumentException("La contraseña es obligatoria");
            }
            trabajador.setPassword(passwordEncoder.encode(trabajador.getPassword()));
            trabajador.setCreatedAt(now);
        } else {
            Trabajador existente = findById(trabajador.getId());
            String password = trabajador.getPassword();
            if (password == null || password.isBlank() || password.equals(existente.getPassword())) {
                trabajador.setPassword(existente.getPassword());
            } else {
                trabajador.setPassword(passwordEncoder.encode(password));
            }
        }
        trabajador.setUpdatedAt(now);
        return trabajadorRepository.save(trabajador);
    }

    @Transactional
    public void deleteById(long id) {
        Trabajador trabajador = findById(id);
        trabajador.setActivo(false);
        trabajador.setUpdatedAt(LocalDateTime.now(clock));
        trabajadorRepository.save(trabajador);
    }
}
