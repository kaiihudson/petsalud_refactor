package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Vacuna;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.VacunaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VacunaServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock VacunaRepository vacunaRepository;
    @Mock CitaRepository citaRepository;
    @Mock NotificacionService notificacionService;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    VacunaService vacunaService;

    private final Usuario propietario = Usuario.builder().id(1).build();

    private Mascota mascota() {
        return Mascota.builder().id(10).nombre("Luna").propietario(propietario).build();
    }

    private Cita cita() {
        return Cita.builder().id(50).mascota(mascota()).build();
    }

    private Vacuna vacuna(long id, LocalDate proximaDosis) {
        return Vacuna.builder().id(id).nombre("Antirrábica").proximaDosis(proximaDosis)
                .cita(cita()).mascota(mascota()).build();
    }

    @Test
    void save_crear_resuelveCitaYDerivaMascota() {
        when(citaRepository.findById(50L)).thenReturn(Optional.of(cita()));
        when(vacunaRepository.save(any(Vacuna.class))).thenAnswer(inv -> inv.getArgument(0));

        Vacuna result = vacunaService.save(Vacuna.builder()
                .nombre("Antirrábica").cita(Cita.builder().id(50).build()).build());

        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getMascota().getId()).isEqualTo(10);
        assertThat(result.getCita().getId()).isEqualTo(50);
    }

    @Test
    void save_citaInexistente_lanza404() {
        when(citaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vacunaService.save(Vacuna.builder()
                .nombre("X").cita(Cita.builder().id(99).build()).build()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findById_inexistente_lanza404() {
        when(vacunaRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vacunaService.findById(1))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void recordarVacunasProximas_notificaSoloVentana7Dias() {
        LocalDate hoy = LocalDate.now(clock);
        Vacuna en3Dias = vacuna(1, hoy.plusDays(3));
        Vacuna en7Dias = vacuna(2, hoy.plusDays(7));
        Vacuna en8Dias = vacuna(3, hoy.plusDays(8));
        Vacuna vencida = vacuna(4, hoy.minusDays(1));
        Vacuna sinDosis = vacuna(5, null);
        when(vacunaRepository.findByMascotaPropietarioId(1L))
                .thenReturn(List.of(en3Dias, en7Dias, en8Dias, vencida, sinDosis));
        when(notificacionService.yaNotificado(anyLong(), any(), any())).thenReturn(false);

        vacunaService.recordarVacunasProximas(propietario);

        verify(notificacionService, times(2))
                .notificar(eq(propietario), eq(TipoNotificacion.VACUNA_RECORDATORIO), any());
    }

    @Test
    void recordarVacunasProximas_yaNotificado_noRepite() {
        LocalDate hoy = LocalDate.now(clock);
        Vacuna proxima = vacuna(1, hoy.plusDays(2));
        when(vacunaRepository.findByMascotaPropietarioId(1L)).thenReturn(List.of(proxima));
        when(notificacionService.yaNotificado(1L, TipoNotificacion.VACUNA_RECORDATORIO, "vacuna #1"))
                .thenReturn(true);

        vacunaService.recordarVacunasProximas(propietario);

        verify(notificacionService, never()).notificar(any(), any(), any());
    }
}
