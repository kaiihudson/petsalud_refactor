package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Venta;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.DetalleVentaRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import com.duoc.petsalud_backend.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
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
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VentaServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock VentaRepository ventaRepository;
    @Mock DetalleVentaRepository detalleVentaRepository;
    @Mock UsuarioRepository usuarioRepository;
    @Mock RegistroRepository registroRepository;
    @Mock ProductoRepository productoRepository;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    VentaService ventaService;

    private Usuario cliente;
    private Producto producto;

    @BeforeEach
    void setUp() {
        cliente = Usuario.builder()
                .id(1).email("cliente@test.cl").password("x").rol(Rol.CLIENTE).build();
        producto = Producto.builder()
                .id(50).nombre("Shampoo").precio(new BigDecimal("10.00")).build();
    }

    private DetalleVenta detalle(int cantidad, String precio) {
        return DetalleVenta.builder()
                .cantidad(cantidad)
                .precioUnitario(new BigDecimal(precio))
                .producto(Producto.builder().id(50).build())
                .build();
    }

    private Venta nuevaVenta(List<DetalleVenta> detalles) {
        Venta venta = Venta.builder()
                .cliente(Usuario.builder().id(1).build())
                .detalles(new java.util.ArrayList<>(detalles))
                .build();
        detalles.forEach(d -> d.setVenta(venta));
        return venta;
    }

    private void mockReferencias() {
        lenient().when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        lenient().when(productoRepository.findById(50L)).thenReturn(Optional.of(producto));
        lenient().when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void save_calculaTotalYAuditoria() {
        mockReferencias();
        Venta venta = nuevaVenta(List.of(
                detalle(2, "10.00"),
                detalle(1, "5.50")
        ));

        Venta result = ventaService.save(venta);

        assertThat(result.getTotal()).isEqualByComparingTo("25.50");
        assertThat(result.getFecha()).isEqualTo(NOW);
        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getUpdatedAt()).isEqualTo(NOW);
        assertThat(result.getCliente()).isSameAs(cliente);
        assertThat(result.getDetalles()).hasSize(2);
        result.getDetalles().forEach(d -> assertThat(d.getVenta()).isSameAs(result));
    }

    @Test
    void save_ventaSinDetalles_totalCero() {
        mockReferencias();
        Venta venta = nuevaVenta(List.of());

        Venta result = ventaService.save(venta);

        assertThat(result.getTotal()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void save_rechazaClienteInexistente() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.empty());
        Venta venta = nuevaVenta(List.of(detalle(1, "10.00")));

        assertThatThrownBy(() -> ventaService.save(venta))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Cliente");
    }

    @Test
    void save_rechazaProductoInexistente() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findById(50L)).thenReturn(Optional.empty());
        Venta venta = nuevaVenta(List.of(detalle(1, "10.00")));

        assertThatThrownBy(() -> ventaService.save(venta))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Producto");
    }

    @Test
    void findById_lanzaNotFound() {
        when(ventaRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> ventaService.findById(999))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByClienteId_delegaAlRepositorio() {
        when(ventaRepository.findByClienteId(1L)).thenReturn(List.of());

        assertThat(ventaService.findByClienteId(1)).isEmpty();
        verify(ventaRepository).findByClienteId(1L);
    }
}
