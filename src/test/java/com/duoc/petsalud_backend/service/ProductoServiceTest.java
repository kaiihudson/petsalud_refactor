package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Proveedor;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.DetalleVentaRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.ProveedorRepository;
import com.duoc.petsalud_backend.repository.SucursalRepository;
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
class ProductoServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock ProductoRepository productoRepository;
    @Mock ProveedorRepository proveedorRepository;
    @Mock SucursalRepository sucursalRepository;
    @Mock DetalleVentaRepository detalleVentaRepository;
    @Mock NotificacionService notificacionService;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    ProductoService productoService;

    private Producto producto(long id) {
        return Producto.builder()
                .id(id).nombre("Juguete").stock(5).stockMinimo(3).precio(new BigDecimal("1000"))
                .categoria(CategoriaProducto.ACCESORIO)
                .proveedor(Proveedor.builder().id(1).build())
                .sucursal(Sucursal.builder().id(2).build())
                .build();
    }

    @Test
    void save_creacion_resuelveRefsYSeteaTimestamps() {
        when(proveedorRepository.findById(1L)).thenReturn(Optional.of(Proveedor.builder().id(1).build()));
        when(sucursalRepository.findById(2L)).thenReturn(Optional.of(Sucursal.builder().id(2).build()));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        Producto saved = productoService.save(producto(0));

        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        assertThat(saved.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void save_actualizacion_noPisaCreatedAt() {
        Producto p = producto(3);
        p.setCreatedAt(NOW.minusDays(1));
        when(proveedorRepository.findById(1L)).thenReturn(Optional.of(Proveedor.builder().id(1).build()));
        when(sucursalRepository.findById(2L)).thenReturn(Optional.of(Sucursal.builder().id(2).build()));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        Producto saved = productoService.save(p);

        assertThat(saved.getCreatedAt()).isEqualTo(NOW.minusDays(1));
        assertThat(saved.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void save_proveedorInexistente_lanzaNotFound() {
        when(proveedorRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productoService.save(producto(0)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void ajustarStock_deltaPositivo_actualizaStock() {
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto(1)));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        Producto saved = productoService.ajustarStock(1, 7);

        assertThat(saved.getStock()).isEqualTo(12);
        assertThat(saved.getUpdatedAt()).isEqualTo(NOW);
    }

    @Test
    void ajustarStock_stockNegativo_lanzaIllegalState() {
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto(1)));

        assertThatThrownBy(() -> productoService.ajustarStock(1, -6))
                .isInstanceOf(IllegalStateException.class);
        verify(productoRepository, never()).save(any());
    }

    @Test
    void deleteById_conVentas_lanzaIllegalState() {
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto(1)));
        when(detalleVentaRepository.findByProductoId(1L))
                .thenReturn(List.of(DetalleVenta.builder().id(1).build()));

        assertThatThrownBy(() -> productoService.deleteById(1))
                .isInstanceOf(IllegalStateException.class);
        verify(productoRepository, never()).delete(any());
    }

    @Test
    void deleteById_sinVentas_elimina() {
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto(1)));
        when(detalleVentaRepository.findByProductoId(1L)).thenReturn(List.of());

        productoService.deleteById(1);

        verify(productoRepository).delete(any(Producto.class));
    }
}
