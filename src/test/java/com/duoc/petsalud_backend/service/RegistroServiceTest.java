package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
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
class RegistroServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock RegistroRepository registroRepository;
    @Mock CitaRepository citaRepository;
    @Mock NotificacionService notificacionService;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    RegistroService registroService;

    private Cita cita(long id, EstadoCita estado) {
        return Cita.builder()
                .id(id).estado(estado).tipo_servicio(ServiceType.CONSULTA)
                .horario(LocalDateTime.now().plusDays(1))
                .mascota(Mascota.builder().id(10).build())
                .trabajador(Trabajador.builder().id(20).build())
                .build();
    }

    private Registro registroNuevo(long citaId) {
        return Registro.builder()
                .diagnostico("Gripe").prognosis("Reposo")
                .cita(Cita.builder().id(citaId).build())
                .build();
    }

    @Test
    void save_creacion_citaConfirmada_derivaRefsDeCita() {
        Cita cita = cita(1, EstadoCita.CONFIRMADA);
        when(citaRepository.findById(1L)).thenReturn(Optional.of(cita));
        when(registroRepository.save(any(Registro.class))).thenAnswer(inv -> inv.getArgument(0));

        Registro saved = registroService.save(registroNuevo(1));

        assertThat(saved.getCita()).isSameAs(cita);
        assertThat(saved.getMascota().getId()).isEqualTo(10);
        assertThat(saved.getTrabajador().getId()).isEqualTo(20);
    }

    @Test
    void save_creacion_citaNoConfirmada_lanzaIllegalState() {
        when(citaRepository.findById(1L)).thenReturn(Optional.of(cita(1, EstadoCita.AGENDADA)));

        assertThatThrownBy(() -> registroService.save(registroNuevo(1)))
                .isInstanceOf(IllegalStateException.class);
        verify(registroRepository, never()).save(any());
    }

    @Test
    void save_creacion_citaInexistente_lanzaNotFound() {
        when(citaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> registroService.save(registroNuevo(99)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void save_actualizacion_noValidaEstadoDeCita() {
        Registro existente = Registro.builder().id(5).diagnostico("Viejo").build();
        when(registroRepository.save(any(Registro.class))).thenAnswer(inv -> inv.getArgument(0));

        Registro saved = registroService.save(existente);

        assertThat(saved.getId()).isEqualTo(5);
        verify(citaRepository, never()).findById(any());
    }

    @Test
    void findByCitaId_delegaAlRepositorio() {
        when(registroRepository.findByCitaId(1L)).thenReturn(Optional.empty());

        assertThat(registroService.findByCitaId(1)).isEmpty();
    }

    @Test
    void findById_encontrado_yNoEncontrado() {
        Registro r = Registro.builder().id(5).build();
        when(registroRepository.findById(5L)).thenReturn(Optional.of(r));
        when(registroRepository.findById(9L)).thenReturn(Optional.empty());

        assertThat(registroService.findById(5)).isSameAs(r);
        assertThatThrownBy(() -> registroService.findById(9))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void finders_deleganAlRepositorio() {
        when(registroRepository.findAll()).thenReturn(java.util.List.of(Registro.builder().id(1).build()));
        when(registroRepository.findByMascotaId(10L)).thenReturn(java.util.List.of());
        when(registroRepository.findByMascotaPropietarioId(5L)).thenReturn(java.util.List.of());
        when(registroRepository.findByTrabajadorId(20L)).thenReturn(java.util.List.of());

        assertThat(registroService.findAll()).hasSize(1);
        assertThat(registroService.findByMascotaId(10)).isEmpty();
        assertThat(registroService.findByMascotaPropietarioId(5)).isEmpty();
        assertThat(registroService.findByTrabajadorId(20)).isEmpty();
    }

    private Usuario propietario() {
        return Usuario.builder().id(1).build();
    }

    private Registro registroConControl(long id, LocalDate proximaConsulta) {
        return Registro.builder().id(id).proximaConsulta(proximaConsulta)
                .mascota(Mascota.builder().id(10).nombre("Luna").build()).build();
    }

    @Test
    void recordarControlesProximos_notificaSoloVentana7Dias() {
        LocalDate hoy = LocalDate.now(clock);
        List<Registro> registros = List.of(
                registroConControl(1, hoy.plusDays(3)),
                registroConControl(2, hoy.plusDays(7)),
                registroConControl(3, hoy.plusDays(8)),
                registroConControl(4, hoy.minusDays(1)),
                registroConControl(5, null));
        when(registroRepository.findByMascotaPropietarioId(1L)).thenReturn(registros);
        when(notificacionService.yaNotificado(anyLong(), any(), any())).thenReturn(false);

        registroService.recordarControlesProximos(propietario());

        verify(notificacionService, times(2))
                .notificar(any(Usuario.class), eq(TipoNotificacion.CONTROL_MEDICO), any());
    }

    @Test
    void recordarControlesProximos_yaNotificado_noRepite() {
        LocalDate hoy = LocalDate.now(clock);
        when(registroRepository.findByMascotaPropietarioId(1L))
                .thenReturn(List.of(registroConControl(1, hoy.plusDays(2))));
        when(notificacionService.yaNotificado(1L, TipoNotificacion.CONTROL_MEDICO, "registro #1"))
                .thenReturn(true);

        registroService.recordarControlesProximos(propietario());

        verify(notificacionService, never()).notificar(any(), any(), any());
    }
}
