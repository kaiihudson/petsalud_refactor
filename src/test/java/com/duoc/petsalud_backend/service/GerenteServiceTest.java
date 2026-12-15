package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.GerenteRepository;
import com.duoc.petsalud_backend.repository.SucursalRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GerenteServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock GerenteRepository gerenteRepository;
    @Mock SucursalRepository sucursalRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    GerenteService gerenteService;

    private Sucursal sucursal() {
        return Sucursal.builder().id(5).direccion("Av. Principal 123").build();
    }

    private Gerente nuevoGerente(Rol rol) {
        return Gerente.builder()
                .email("gerente@test.cl").password("clave").rol(rol)
                .sucursal(Sucursal.builder().id(5).build())
                .build();
    }

    @Test
    void save_creaGerente_conRolValido() {
        when(sucursalRepository.findById(5L)).thenReturn(Optional.of(sucursal()));
        when(passwordEncoder.encode("clave")).thenReturn("encoded");
        when(gerenteRepository.save(any(Gerente.class))).thenAnswer(inv -> inv.getArgument(0));

        Gerente result = gerenteService.save(nuevoGerente(Rol.GTE_SUCURSAL));

        assertThat(result.getPassword()).isEqualTo("encoded");
        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getSucursal().getId()).isEqualTo(5);
    }

    @Test
    void save_rechazaRolNoGerente() {
        assertThatThrownBy(() -> gerenteService.save(nuevoGerente(Rol.VETERINARIO)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Rol no válido");
    }

    @Test
    void save_rechazaSucursalInexistente() {
        when(sucursalRepository.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> gerenteService.save(nuevoGerente(Rol.GTE_SUCURSAL)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Sucursal");
    }

    @Test
    void deleteById_esSoftDelete() {
        Gerente gerente = nuevoGerente(Rol.GTE_SUCURSAL);
        gerente.setId(4);
        when(gerenteRepository.findById(4L)).thenReturn(Optional.of(gerente));
        when(gerenteRepository.save(any(Gerente.class))).thenAnswer(inv -> inv.getArgument(0));

        gerenteService.deleteById(4);

        assertThat(gerente.isActivo()).isFalse();
        assertThat(gerente.getUpdatedAt()).isEqualTo(NOW);
    }
}
