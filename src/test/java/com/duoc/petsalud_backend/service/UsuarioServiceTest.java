package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock UsuarioRepository usuarioRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    UsuarioService usuarioService;

    private Usuario nuevoUsuario() {
        return Usuario.builder()
                .email("nuevo@test.cl").password("hash").rol(Rol.CLIENTE)
                .build();
    }

    @Test
    void save_creaConAuditoriaYPasswordHasheado() {
        lenient().when(passwordEncoder.encode("hash")).thenReturn("encoded");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario result = usuarioService.save(nuevoUsuario());

        assertThat(result.getPassword()).isEqualTo("encoded");
        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
        assertThat(result.isActivo()).isTrue();
    }

    @Test
    void save_rechazaRolDeSubtipo() {
        Usuario usuario = nuevoUsuario();
        usuario.setRol(Rol.VETERINARIO);

        assertThatThrownBy(() -> usuarioService.save(usuario))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Rol no válido");
    }

    @Test
    void save_rechazaPasswordVaciaEnCreacion() {
        Usuario usuario = nuevoUsuario();
        usuario.setPassword("  ");

        assertThatThrownBy(() -> usuarioService.save(usuario))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contraseña");
    }

    @Test
    void save_actualizaSinTocarCreatedAt() {
        Usuario existente = nuevoUsuario();
        existente.setId(7);
        LocalDateTime creado = NOW.minusDays(5);
        existente.setCreatedAt(creado);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(existente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario result = usuarioService.save(existente);

        assertThat(result.getCreatedAt()).isEqualTo(creado);
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
        assertThat(result.getPassword()).isEqualTo("hash");
    }

    @Test
    void save_actualizacionConPasswordNueva_laHashea() {
        Usuario existente = nuevoUsuario();
        existente.setId(7);
        existente.setPassword("hash-viejo");
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(existente));
        when(passwordEncoder.encode("nueva-clave")).thenReturn("encoded-nueva");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario update = nuevoUsuario();
        update.setId(7);
        update.setPassword("nueva-clave");
        Usuario result = usuarioService.save(update);

        assertThat(result.getPassword()).isEqualTo("encoded-nueva");
    }

    @Test
    void deleteById_esSoftDelete() {
        Usuario usuario = nuevoUsuario();
        usuario.setId(7);
        usuario.setActivo(true);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        usuarioService.deleteById(7);

        assertThat(usuario.isActivo()).isFalse();
        assertThat(usuario.getUpdatedAt()).isEqualTo(NOW);
        verify(usuarioRepository).save(usuario);
    }

    @Test
    void deleteById_lanzaNotFound() {
        when(usuarioRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> usuarioService.deleteById(999))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void anonimizar_borraPiiYDesactiva() {
        Usuario usuario = nuevoUsuario();
        usuario.setId(7);
        usuario.setNombre("Juan");
        usuario.setApellido("Perez");
        usuario.setTelefono("+56912345678");
        usuario.setDireccion("Calle 1");
        usuario.setActivo(true);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode(any())).thenReturn("randomHash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        usuarioService.anonimizar(7);

        assertThat(usuario.getEmail()).isEqualTo("eliminado+7@anon.local");
        assertThat(usuario.getNombre()).isEqualTo("ELIMINADO");
        assertThat(usuario.getApellido()).isEqualTo("ELIMINADO");
        assertThat(usuario.getTelefono()).isNull();
        assertThat(usuario.getDireccion()).isNull();
        assertThat(usuario.getPassword()).isEqualTo("randomHash");
        assertThat(usuario.isActivo()).isFalse();
        assertThat(usuario.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void findByEmail_delegaAlRepositorio() {
        when(usuarioRepository.findByEmail("a@b.cl")).thenReturn(Optional.empty());

        assertThat(usuarioService.findByEmail("a@b.cl")).isEmpty();
    }
}
