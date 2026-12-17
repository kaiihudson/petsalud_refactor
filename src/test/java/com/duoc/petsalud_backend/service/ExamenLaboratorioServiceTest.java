package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.ExamenLaboratorio;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.ExamenLaboratorioRepository;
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
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExamenLaboratorioServiceTest {


    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock ExamenLaboratorioRepository examenRepository;
    @Mock CitaRepository citaRepository;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    ExamenLaboratorioService examenService;

    private Cita cita() {
        return Cita.builder().id(50)
                .mascota(Mascota.builder().id(10).build()).build();
    }

    @Test
    void save_crear_resuelveCitaYDerivaMascota() {
        when(citaRepository.findById(50L)).thenReturn(Optional.of(cita()));
        when(examenRepository.save(any(ExamenLaboratorio.class))).thenAnswer(inv -> inv.getArgument(0));

        ExamenLaboratorio result = examenService.save(ExamenLaboratorio.builder()
                .tipo("Hemograma").cita(Cita.builder().id(50).build()).build());

        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getMascota().getId()).isEqualTo(10);
        assertThat(result.getCita().getId()).isEqualTo(50);
    }

    @Test
    void save_citaInexistente_lanza404() {
        when(citaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> examenService.save(ExamenLaboratorio.builder()
                .tipo("X").cita(Cita.builder().id(99).build()).build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void save_actualizar_noTocaMascotaNiCreatedAt() {
        ExamenLaboratorio existente = ExamenLaboratorio.builder().id(1)
                .tipo("Viejo").mascota(Mascota.builder().id(10).build())
                .cita(cita()).createdAt(NOW.minusDays(1)).build();
        when(citaRepository.findById(50L)).thenReturn(Optional.of(cita()));
        when(examenRepository.save(any(ExamenLaboratorio.class))).thenAnswer(inv -> inv.getArgument(0));

        ExamenLaboratorio result = examenService.save(existente);

        assertThat(result.getCreatedAt()).isEqualTo(NOW.minusDays(1));
        assertThat(result.getMascota().getId()).isEqualTo(10);
    }

    @Test
    void findById_inexistente_lanza404() {
        when(examenRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> examenService.findById(1))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
