package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.GerenteRepository;
import com.duoc.petsalud_backend.repository.SucursalRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class GerenteService {

    private static final Set<Rol> ROLES_GERENTE = Set.of(Rol.GTE_SUCURSAL);

    private final GerenteRepository gerenteRepository;
    private final SucursalRepository sucursalRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public GerenteService(GerenteRepository gerenteRepository,
                          SucursalRepository sucursalRepository,
                          PasswordEncoder passwordEncoder,
                          Clock clock) {
        this.gerenteRepository = gerenteRepository;
        this.sucursalRepository = sucursalRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public List<Gerente> findAll() {
        return gerenteRepository.findAll();
    }

    public Gerente findById(long id) {
        return gerenteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Gerente no encontrado: " + id));
    }

    public List<Gerente> findBySucursalId(long sucursalId) {
        return gerenteRepository.findBySucursalId(sucursalId);
    }

    @Transactional
    public Gerente save(Gerente gerente) {
        if (!ROLES_GERENTE.contains(gerente.getRol())) {
            throw new IllegalArgumentException("Rol no válido para gerente: " + gerente.getRol());
        }
        Sucursal sucursal = sucursalRepository.findById(gerente.getSucursal().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Sucursal no encontrada: " + gerente.getSucursal().getId()));
        gerente.setSucursal(sucursal);

        LocalDateTime now = LocalDateTime.now(clock);
        if (gerente.getId() == 0) {
            if (gerente.getPassword() == null || gerente.getPassword().isBlank()) {
                throw new IllegalArgumentException("La contraseña es obligatoria");
            }
            gerente.setPassword(passwordEncoder.encode(gerente.getPassword()));
            gerente.setCreatedAt(now);
        } else {
            Gerente existente = findById(gerente.getId());
            String password = gerente.getPassword();
            if (password == null || password.isBlank() || password.equals(existente.getPassword())) {
                gerente.setPassword(existente.getPassword());
            } else {
                gerente.setPassword(passwordEncoder.encode(password));
            }
        }
        gerente.setUpdatedAt(now);
        return gerenteRepository.save(gerente);
    }

    @Transactional
    public void deleteById(long id) {
        Gerente gerente = findById(id);
        gerente.setActivo(false);
        gerente.setUpdatedAt(LocalDateTime.now(clock));
        gerenteRepository.save(gerente);
    }
}
