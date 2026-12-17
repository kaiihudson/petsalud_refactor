package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.GerenteRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.SucursalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SucursalServiceTest {

    @Mock SucursalRepository sucursalRepository;
    @Mock ProductoRepository productoRepository;
    @Mock GerenteRepository gerenteRepository;

    @InjectMocks
    SucursalService sucursalService;

    @Test
    void save_delegaAlRepositorio() {
        when(sucursalRepository.save(any(Sucursal.class))).thenAnswer(inv -> inv.getArgument(0));

        Sucursal saved = sucursalService.save(Sucursal.builder().direccion("Calle 1").build());

        assertThat(saved.getDireccion()).isEqualTo("Calle 1");
    }

    @Test
    void deleteById_conGerente_lanzaIllegalState() {
        when(sucursalRepository.findById(1L)).thenReturn(Optional.of(Sucursal.builder().id(1).build()));
        when(productoRepository.findBySucursalId(1L)).thenReturn(List.of());
        when(gerenteRepository.findBySucursalId(1L))
                .thenReturn(List.of(Gerente.builder().id(1).build()));

        assertThatThrownBy(() -> sucursalService.deleteById(1))
                .isInstanceOf(IllegalStateException.class);
        verify(sucursalRepository, never()).delete(any());
    }

    @Test
    void deleteById_sinAsociaciones_elimina() {
        when(sucursalRepository.findById(1L)).thenReturn(Optional.of(Sucursal.builder().id(1).build()));
        when(productoRepository.findBySucursalId(1L)).thenReturn(List.of());
        when(gerenteRepository.findBySucursalId(1L)).thenReturn(List.of());

        sucursalService.deleteById(1);

        verify(sucursalRepository).delete(any(Sucursal.class));
    }

    @Test
    void findById_inexistente_lanzaNotFound() {
        when(sucursalRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sucursalService.findById(9))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
