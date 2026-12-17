package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Notificacion;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.GerenteRepository;
import com.duoc.petsalud_backend.repository.NotificacionRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificacionServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock NotificacionRepository notificacionRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock GerenteRepository gerenteRepository;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    NotificacionService notificacionService;

    private Producto producto(int stock, int stockMinimo) {
        return Producto.builder()
                .id(1).nombre("Juguete").stock(stock).stockMinimo(stockMinimo)
                .sucursal(Sucursal.builder().id(2).direccion("Av. Principal 123").build())
                .build();
    }

    private void stubDestinatarios() {
        when(gerenteRepository.findBySucursalIdAndActivoTrue(2L))
                .thenReturn(List.of(Gerente.builder().id(10).rol(Rol.GTE_SUCURSAL).build()));
        when(usuarioRepository.findByRolAndActivoTrue(Rol.INVENTARIO))
                .thenReturn(List.of(Usuario.builder().id(20).rol(Rol.INVENTARIO).build()));
        when(notificacionRepository.save(any(Notificacion.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void alertarStock_stockBajo_notificaGerenteEInventario() {
        stubDestinatarios();
        // minimo=10 -> critico=5; stock=7 -> bajo
        notificacionService.alertarStockSiCorresponde(producto(7, 10));

        ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificacionRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(n -> {
                    assertThat(n.getTipo()).isEqualTo(TipoNotificacion.STOCK_BAJO);
                    assertThat(n.isLeida()).isFalse();
                });
        assertThat(captor.getAllValues().stream().map(n -> n.getUsuario().getId()))
                .containsExactlyInAnyOrder(10L, 20L);
    }

    @Test
    void alertarStock_stockCritico_usaTipoCritico() {
        stubDestinatarios();
        // minimo=10 -> critico=5; stock=5 -> critico
        notificacionService.alertarStockSiCorresponde(producto(5, 10));

        ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificacionRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(n -> assertThat(n.getTipo()).isEqualTo(TipoNotificacion.STOCK_CRITICO));
    }

    @Test
    void alertarStock_stockCritico_escalasA_gteYAdmin() {
        stubDestinatarios();
        when(usuarioRepository.findByRolAndActivoTrue(Rol.GTE_GRAL))
                .thenReturn(List.of(Usuario.builder().id(30).rol(Rol.GTE_GRAL).build()));
        when(usuarioRepository.findByRolAndActivoTrue(Rol.ADMINISTRADOR))
                .thenReturn(List.of(Usuario.builder().id(40).rol(Rol.ADMINISTRADOR).build()));
        // minimo=10 -> critico=5; stock=5 -> critico
        notificacionService.alertarStockSiCorresponde(producto(5, 10));

        ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificacionRepository, times(4)).save(captor.capture());
        assertThat(captor.getAllValues().stream().map(n -> n.getUsuario().getId()))
                .containsExactlyInAnyOrder(10L, 20L, 30L, 40L);
    }

    @Test
    void notificarMasiva_notificaTodosLosClientes() {
        when(usuarioRepository.findByRolAndActivoTrue(Rol.CLIENTE))
                .thenReturn(List.of(
                        Usuario.builder().id(1).rol(Rol.CLIENTE).build(),
                        Usuario.builder().id(2).rol(Rol.CLIENTE).build()));
        when(notificacionRepository.save(any(Notificacion.class))).thenAnswer(inv -> inv.getArgument(0));

        int enviados = notificacionService.notificarMasiva("20% dcto en pipetas");

        assertThat(enviados).isEqualTo(2);
        ArgumentCaptor<Notificacion> captor = ArgumentCaptor.forClass(Notificacion.class);
        verify(notificacionRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(n -> {
                    assertThat(n.getTipo()).isEqualTo(TipoNotificacion.PROMOCION);
                    assertThat(n.getMensaje()).isEqualTo("20% dcto en pipetas");
                });
    }

    @Test
    void alertarStock_sobreMinimo_noNotifica() {
        notificacionService.alertarStockSiCorresponde(producto(11, 10));

        verify(notificacionRepository, never()).save(any());
    }

    @Test
    void marcarLeida_otraPersona_retorna404() {
        Notificacion n = Notificacion.builder().id(1)
                .usuario(Usuario.builder().id(5).build()).build();
        when(notificacionRepository.findById(1L)).thenReturn(Optional.of(n));

        assertThatThrownBy(() -> notificacionService.marcarLeida(1, 99))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void marcarTodasLeidas_delegaAlRepositorio() {
        when(notificacionRepository.marcarTodasLeidas(5L)).thenReturn(3);

        assertThat(notificacionService.marcarTodasLeidas(5)).isEqualTo(3);
        verify(notificacionRepository).marcarTodasLeidas(5L);
    }

    @Test
    void yaNotificado_delegaAlRepositorio() {
        when(notificacionRepository.existsByUsuarioIdAndTipoAndMensajeContaining(5L,
                TipoNotificacion.CITA_RECORDATORIO, "cita #1")).thenReturn(true);

        assertThat(notificacionService.yaNotificado(5, TipoNotificacion.CITA_RECORDATORIO, "cita #1")).isTrue();
    }

    @Test
    void marcarLeida_dueno_marcaLeida() {
        Notificacion n = Notificacion.builder().id(1)
                .usuario(Usuario.builder().id(5).build()).build();
        when(notificacionRepository.findById(1L)).thenReturn(Optional.of(n));
        when(notificacionRepository.save(any(Notificacion.class))).thenAnswer(inv -> inv.getArgument(0));

        Notificacion result = notificacionService.marcarLeida(1, 5);

        assertThat(result.isLeida()).isTrue();
        verify(notificacionRepository).save(n);
    }
}
