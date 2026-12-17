package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MascotaServiceTest {


    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock MascotaRepository mascotaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock NotificacionService notificacionService;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    MascotaService mascotaService;

    private Mascota mascota(long id, boolean activo) {
        return Mascota.builder()
                .id(id).nombre("Firulais").especie("Perro")
                .propietario(Usuario.builder().id(5).build())
                .activo(activo)
                .build();
    }

    @Test
    void findById_inactiva_lanzaNotFound() {
        when(mascotaRepository.findById(1L)).thenReturn(Optional.of(mascota(1, false)));

        assertThatThrownBy(() -> mascotaService.findById(1))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findAll_usaFinderDeActivas() {
        when(mascotaRepository.findAllByActivoTrue()).thenReturn(java.util.List.of(mascota(1, true)));

        assertThat(mascotaService.findAll()).hasSize(1);
        verify(mascotaRepository).findAllByActivoTrue();
    }

    @Test
    void findByPropietarioId_usaFinderDeActivas() {
        when(mascotaRepository.findByPropietarioIdAndActivoTrue(5L))
                .thenReturn(java.util.List.of(mascota(1, true)));

        assertThat(mascotaService.findByPropietarioId(5)).hasSize(1);
        verify(mascotaRepository).findByPropietarioIdAndActivoTrue(5L);
    }

    @Test
    void save_nueva_seteaAuditoriaYNotifica() {
        Mascota m = mascota(0, true);
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(Usuario.builder().id(5).build()));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        Mascota saved = mascotaService.save(m);

        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getUpdatedAt()).isEqualTo(NOW);
        verify(notificacionService).notificar(any(), any(), any());
    }

    @Test
    void save_existente_noSeteaCreatedAtNiNotifica() {
        Mascota m = mascota(1, true);
        m.setCreatedAt(NOW.minusDays(1));
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(Usuario.builder().id(5).build()));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        mascotaService.save(m);

        assertThat(m.getCreatedAt()).isEqualTo(NOW.minusDays(1));
        verify(notificacionService, org.mockito.Mockito.never()).notificar(any(), any(), any());
    }

    @Test
    void save_propietarioNoEncontrado_lanzaNotFound() {
        Mascota m = mascota(0, true);
        when(usuarioRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mascotaService.save(m))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteById_esSoftDelete() {
        Mascota m = mascota(1, true);
        when(mascotaRepository.findById(1L)).thenReturn(Optional.of(m));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        mascotaService.deleteById(1);

        assertThat(m.isActivo()).isFalse();
        assertThat(m.getUpdatedAt()).isEqualTo(NOW);
        verify(mascotaRepository).save(m);
    }

    @Test
    void deleteById_yaInactiva_lanzaNotFound() {
        when(mascotaRepository.findById(1L)).thenReturn(Optional.of(mascota(1, false)));

        assertThatThrownBy(() -> mascotaService.deleteById(1))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
