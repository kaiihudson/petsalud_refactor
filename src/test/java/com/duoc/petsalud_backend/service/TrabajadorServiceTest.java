package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.TrabajadorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrabajadorServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock TrabajadorRepository trabajadorRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    TrabajadorService trabajadorService;

    private Trabajador nuevoTrabajador(Rol rol) {
        return Trabajador.builder()
                .email("trabajador@test.cl").password("clave").rol(rol)
                .build();
    }

    @Test
    void save_creaTrabajador_conRolValido() {
        when(passwordEncoder.encode("clave")).thenReturn("encoded");
        when(trabajadorRepository.save(any(Trabajador.class))).thenAnswer(inv -> inv.getArgument(0));

        Trabajador result = trabajadorService.save(nuevoTrabajador(Rol.VETERINARIO));

        assertThat(result.getPassword()).isEqualTo("encoded");
        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void save_rechazaRolNoTrabajador() {
        assertThatThrownBy(() -> trabajadorService.save(nuevoTrabajador(Rol.CLIENTE)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Rol no válido");
    }

    @Test
    void save_rechazaRolGerente() {
        assertThatThrownBy(() -> trabajadorService.save(nuevoTrabajador(Rol.GTE_SUCURSAL)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findAll_delegaAlRepositorio() {
        when(trabajadorRepository.findAll()).thenReturn(java.util.List.of(nuevoTrabajador(Rol.VETERINARIO)));

        assertThat(trabajadorService.findAll()).hasSize(1);
    }

    @Test
    void save_creacion_passwordEnBlanco_lanzaIllegalArgument() {
        Trabajador t = nuevoTrabajador(Rol.VETERINARIO);
        t.setPassword("  ");

        assertThatThrownBy(() -> trabajadorService.save(t))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contraseña");
    }

    @Test
    void save_actualizacion_passwordEnBlanco_conservaHash() {
        Trabajador existente = nuevoTrabajador(Rol.VETERINARIO);
        existente.setId(3);
        existente.setPassword("hash-viejo");
        Trabajador update = nuevoTrabajador(Rol.VETERINARIO);
        update.setId(3);
        update.setPassword("");
        when(trabajadorRepository.findById(3L)).thenReturn(Optional.of(existente));
        when(trabajadorRepository.save(any(Trabajador.class))).thenAnswer(inv -> inv.getArgument(0));

        Trabajador result = trabajadorService.save(update);

        assertThat(result.getPassword()).isEqualTo("hash-viejo");
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void save_actualizacion_passwordNueva_recodifica() {
        Trabajador existente = nuevoTrabajador(Rol.VETERINARIO);
        existente.setId(3);
        existente.setPassword("hash-viejo");
        Trabajador update = nuevoTrabajador(Rol.VETERINARIO);
        update.setId(3);
        update.setPassword("nueva-clave");
        when(trabajadorRepository.findById(3L)).thenReturn(Optional.of(existente));
        when(passwordEncoder.encode("nueva-clave")).thenReturn("hash-nuevo");
        when(trabajadorRepository.save(any(Trabajador.class))).thenAnswer(inv -> inv.getArgument(0));

        Trabajador result = trabajadorService.save(update);

        assertThat(result.getPassword()).isEqualTo("hash-nuevo");
    }

    @Test
    void findById_lanzaNotFound() {
        when(trabajadorRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> trabajadorService.findById(999))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteById_esSoftDelete() {
        Trabajador trabajador = nuevoTrabajador(Rol.VETERINARIO);
        trabajador.setId(3);
        when(trabajadorRepository.findById(3L)).thenReturn(Optional.of(trabajador));
        when(trabajadorRepository.save(any(Trabajador.class))).thenAnswer(inv -> inv.getArgument(0));

        trabajadorService.deleteById(3);

        assertThat(trabajador.isActivo()).isFalse();
        assertThat(trabajador.getUpdatedAt()).isEqualTo(NOW);
    }
}
