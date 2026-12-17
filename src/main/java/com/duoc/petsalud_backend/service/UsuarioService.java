package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class UsuarioService {

    private static final Set<Rol> ROLES_USUARIO = Set.of(Rol.ADMINISTRADOR, Rol.GTE_GRAL, Rol.CLIENTE);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public List<Usuario> findAll() {
        return usuarioRepository.findAll();
    }

    public Usuario findById(long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado: " + id));
    }

    public Optional<Usuario> findByEmail(String email) {
        return usuarioRepository.findByEmail(email);
    }

    @Transactional
    public Usuario save(Usuario usuario) {
        if (!ROLES_USUARIO.contains(usuario.getRol())) {
            throw new IllegalArgumentException("Rol no válido para usuario base: " + usuario.getRol());
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (usuario.getId() == 0) {
            if (usuario.getPassword() == null || usuario.getPassword().isBlank()) {
                throw new IllegalArgumentException("La contraseña es obligatoria");
            }
            usuario.setPassword(passwordEncoder.encode(usuario.getPassword()));
            usuario.setCreatedAt(now);
        } else {
            Usuario existente = findById(usuario.getId());
            String password = usuario.getPassword();
            if (password == null || password.isBlank() || password.equals(existente.getPassword())) {
                usuario.setPassword(existente.getPassword());
            } else {
                usuario.setPassword(passwordEncoder.encode(password));
            }
        }
        usuario.setUpdatedAt(now);
        return usuarioRepository.save(usuario);
    }

    @Transactional
    public void deleteById(long id) {
        Usuario usuario = findById(id);
        usuario.setActivo(false);
        usuario.setUpdatedAt(LocalDateTime.now(clock));
        usuarioRepository.save(usuario);
    }

    @Transactional
    public void anonimizar(long id) {
        Usuario usuario = findById(id);
        usuario.setEmail("eliminado+" + id + "@anon.local");
        usuario.setNombre("ELIMINADO");
        usuario.setApellido("ELIMINADO");
        usuario.setTelefono(null);
        usuario.setDireccion(null);
        usuario.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        usuario.setActivo(false);
        usuario.setUpdatedAt(LocalDateTime.now(clock));
        usuarioRepository.save(usuario);
    }
}
