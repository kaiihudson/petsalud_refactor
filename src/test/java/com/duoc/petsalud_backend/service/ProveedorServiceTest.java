package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Proveedor;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.ProveedorRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProveedorServiceTest {

    @Mock ProveedorRepository proveedorRepository;
    @Mock ProductoRepository productoRepository;

    @InjectMocks
    ProveedorService proveedorService;

    @Test
    void deleteById_conProductos_lanzaIllegalState() {
        when(proveedorRepository.findById(1L)).thenReturn(Optional.of(Proveedor.builder().id(1).build()));
        when(productoRepository.findByProveedorId(1L))
                .thenReturn(List.of(Producto.builder().id(1).build()));

        assertThatThrownBy(() -> proveedorService.deleteById(1))
                .isInstanceOf(IllegalStateException.class);
        verify(proveedorRepository, never()).delete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void deleteById_sinProductos_elimina() {
        when(proveedorRepository.findById(1L)).thenReturn(Optional.of(Proveedor.builder().id(1).build()));
        when(productoRepository.findByProveedorId(1L)).thenReturn(List.of());

        proveedorService.deleteById(1);

        verify(proveedorRepository).delete(org.mockito.ArgumentMatchers.any(Proveedor.class));
    }

    @Test
    void findById_inexistente_lanzaNotFound() {
        when(proveedorRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> proveedorService.findById(9))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
