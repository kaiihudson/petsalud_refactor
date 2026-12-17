package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Venta;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import com.duoc.petsalud_backend.repository.VentaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock VentaRepository ventaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock RegistroRepository registroRepository;
    @Mock ProductoRepository productoRepository;
    @Mock NotificacionService notificacionService;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    VentaService ventaService;

    private Producto producto(long id, int stock, String precio) {
        return Producto.builder().id(id).nombre("Juguete").stock(stock)
                .precio(new BigDecimal(precio)).build();
    }

    private Venta ventaConDetalle(Producto producto, int cantidad) {
        DetalleVenta detalle = DetalleVenta.builder()
                .cantidad(cantidad).producto(Producto.builder().id(producto.getId()).build())
                .build();
        return Venta.builder()
                .cliente(Usuario.builder().id(5).build())
                .detalles(new java.util.ArrayList<>(List.of(detalle)))
                .build();
    }

    private void stubClienteYProducto(Producto producto) {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(Usuario.builder().id(5).build()));
        when(productoRepository.findById(producto.getId())).thenReturn(Optional.of(producto));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void save_descuentaStockYCalculaTotal() {
        Producto p = producto(1, 10, "1000");
        stubClienteYProducto(p);

        Venta saved = ventaService.save(ventaConDetalle(p, 3));

        assertThat(p.getStock()).isEqualTo(7);
        assertThat(saved.getTotal()).isEqualByComparingTo(new BigDecimal("3000"));
        assertThat(saved.getFecha()).isEqualTo(NOW);
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        verify(productoRepository).save(p);
    }

    @Test
    void save_stockInsuficiente_lanzaIllegalState() {
        Producto p = producto(1, 2, "1000");
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(Usuario.builder().id(5).build()));
        when(productoRepository.findById(1L)).thenReturn(Optional.of(p));

        assertThatThrownBy(() -> ventaService.save(ventaConDetalle(p, 3)))
                .isInstanceOf(IllegalStateException.class);
        verify(productoRepository, never()).save(any());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    void save_sinDetalles_lanzaIllegalArgument() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(Usuario.builder().id(5).build()));

        Venta venta = Venta.builder()
                .cliente(Usuario.builder().id(5).build())
                .detalles(new java.util.ArrayList<>())
                .build();

        assertThatThrownBy(() -> ventaService.save(venta))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void save_precioUnitarioExplicito_respetaPrecioEnviado() {
        Producto p = producto(1, 10, "1000");
        stubClienteYProducto(p);
        Venta venta = ventaConDetalle(p, 2);
        venta.getDetalles().get(0).setPrecioUnitario(new BigDecimal("500"));

        Venta saved = ventaService.save(venta);

        assertThat(saved.getTotal()).isEqualByComparingTo(new BigDecimal("1000"));
    }

    @Test
    void save_conRegistro_resuelveRegistro() {
        Producto p = producto(1, 10, "1000");
        stubClienteYProducto(p);
        when(registroRepository.findById(9L))
                .thenReturn(Optional.of(Registro.builder().id(9).build()));
        Venta venta = ventaConDetalle(p, 1);
        venta.setRegistro(Registro.builder().id(9).build());

        Venta saved = ventaService.save(venta);

        assertThat(saved.getRegistro().getId()).isEqualTo(9);
    }

    @Test
    void save_clienteInexistente_lanzaNotFound() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ventaService.save(ventaConDetalle(producto(1, 1, "1"), 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
