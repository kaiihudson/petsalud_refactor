package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.MascotaRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.TrabajadorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CitaServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock CitaRepository citaRepository;
    @Mock MascotaRepository mascotaRepository;
    @Mock TrabajadorRepository trabajadorRepository;
    @Mock RegistroRepository registroRepository;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    CitaService citaService;

    private Usuario propietario;
    private Mascota mascota;
    private Trabajador trabajador;

    @BeforeEach
    void setUp() {
        propietario = Usuario.builder()
                .id(1).email("dueno@test.cl").password("x").rol(Rol.CLIENTE).activo(true)
                .build();
        mascota = Mascota.builder()
                .id(10).nombre("Firulais").propietario(propietario).build();
        trabajador = Trabajador.builder()
                .id(20).email("vet@test.cl").password("x").rol(Rol.VETERINARIO).activo(true)
                .build();
    }

    private Cita nuevaCita(LocalDateTime horario) {
        return Cita.builder()
                .motivo("Control")
                .horario(horario)
                .tipo_servicio(ServiceType.CONSULTA)
                .mascota(Mascota.builder().id(10).build())
                .trabajador(Trabajador.builder().id(20).build())
                .build();
    }

    private void mockReferencias() {
        lenient().when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        lenient().when(trabajadorRepository.findById(20L)).thenReturn(Optional.of(trabajador));
        lenient().when(citaRepository.findByTrabajadorId(20L)).thenReturn(List.of());
        lenient().when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void save_creaCita_conAuditoria() {
        mockReferencias();
        Cita cita = nuevaCita(NOW.plusDays(1));

        Cita result = citaService.save(cita);

        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
        assertThat(result.getEstado()).isEqualTo(EstadoCita.AGENDADA);
        assertThat(result.getMascota()).isSameAs(mascota);
        assertThat(result.getTrabajador()).isSameAs(trabajador);
    }

    @Test
    void save_rechazaHorarioEnElPasado() {
        mockReferencias();
        Cita cita = nuevaCita(NOW.minusMinutes(1));

        assertThatThrownBy(() -> citaService.save(cita))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("pasado");
        verify(citaRepository, never()).save(any());
    }

    @Test
    void save_rechazaTrabajadorInactivo() {
        mockReferencias();
        trabajador.setActivo(false);

        assertThatThrownBy(() -> citaService.save(nuevaCita(NOW.plusDays(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("trabajador");
    }

    @Test
    void save_rechazaPropietarioInactivo() {
        mockReferencias();
        propietario.setActivo(false);

        assertThatThrownBy(() -> citaService.save(nuevaCita(NOW.plusDays(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("propietario");
    }

    @Test
    void save_rechazaConflictoDeHorario() {
        mockReferencias();
        Cita existente = Cita.builder()
                .id(99).horario(NOW.plusDays(1).plusMinutes(15))
                .estado(EstadoCita.CONFIRMADA).build();
        when(citaRepository.findByTrabajadorId(20L)).thenReturn(List.of(existente));

        assertThatThrownBy(() -> citaService.save(nuevaCita(NOW.plusDays(1))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("horario");
    }

    @Test
    void save_permiteCitaCanceladaEnMismoHorario() {
        mockReferencias();
        Cita cancelada = Cita.builder()
                .id(99).horario(NOW.plusDays(1))
                .estado(EstadoCita.CANCELADA).build();
        when(citaRepository.findByTrabajadorId(20L)).thenReturn(List.of(cancelada));

        Cita result = citaService.save(nuevaCita(NOW.plusDays(1)));

        assertThat(result).isNotNull();
    }

    @Test
    void save_permiteHorarioNoSolapado() {
        mockReferencias();
        Cita existente = Cita.builder()
                .id(99).horario(NOW.plusDays(1).plusMinutes(45))
                .estado(EstadoCita.AGENDADA).build();
        when(citaRepository.findByTrabajadorId(20L)).thenReturn(List.of(existente));

        Cita result = citaService.save(nuevaCita(NOW.plusDays(1)));

        assertThat(result).isNotNull();
    }

    @Test
    void cambiarEstado_permiteTransicionValida() {
        Cita cita = nuevaCita(NOW.plusDays(1));
        cita.setId(5);
        when(citaRepository.findById(5L)).thenReturn(Optional.of(cita));
        when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        Cita result = citaService.cambiarEstado(5, EstadoCita.CONFIRMADA);

        assertThat(result.getEstado()).isEqualTo(EstadoCita.CONFIRMADA);
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void cambiarEstado_rechazaTransicionInvalida() {
        Cita cita = nuevaCita(NOW.plusDays(1));
        cita.setId(5);
        cita.setEstado(EstadoCita.AGENDADA);
        when(citaRepository.findById(5L)).thenReturn(Optional.of(cita));

        assertThatThrownBy(() -> citaService.cambiarEstado(5, EstadoCita.COMPLETADA))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no permitida");
        verify(citaRepository, never()).save(any());
    }

    @Test
    void cambiarEstado_estadoTerminalNoTransiciona() {
        Cita cita = nuevaCita(NOW.plusDays(1));
        cita.setId(5);
        cita.setEstado(EstadoCita.COMPLETADA);
        when(citaRepository.findById(5L)).thenReturn(Optional.of(cita));

        assertThatThrownBy(() -> citaService.cambiarEstado(5, EstadoCita.CANCELADA))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void findById_lanzaNotFound() {
        when(citaRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> citaService.findById(999))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deleteById_bloqueadoSiTieneRegistro() {
        Cita cita = nuevaCita(NOW.plusDays(1));
        cita.setId(5);
        when(citaRepository.findById(5L)).thenReturn(Optional.of(cita));
        when(registroRepository.findByCitaId(5L)).thenReturn(Optional.of(new com.duoc.petsalud_backend.entity.Registro()));

        assertThatThrownBy(() -> citaService.deleteById(5))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("registro");
        verify(citaRepository, never()).delete(any());
    }
}
