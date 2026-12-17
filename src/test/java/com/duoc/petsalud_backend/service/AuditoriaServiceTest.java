package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.AccionAuditoria;
import com.duoc.petsalud_backend.entity.Auditoria;
import com.duoc.petsalud_backend.repository.AuditoriaRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 17, 10, 0);

    @Mock AuditoriaRepository auditoriaRepository;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    AuditoriaService auditoriaService;

    @Test
    void registrarPersisteTodosLosCampos() {
        auditoriaService.registrar(7L, "VETERINARIO", AccionAuditoria.READ,
                "Registro", 42L, "RegistroController.findById", null);

        ArgumentCaptor<Auditoria> captor = ArgumentCaptor.forClass(Auditoria.class);
        verify(auditoriaRepository).save(captor.capture());
        Auditoria saved = captor.getValue();
        assertThat(saved.getFecha()).isEqualTo(NOW);
        assertThat(saved.getUsuarioId()).isEqualTo(7L);
        assertThat(saved.getRol()).isEqualTo("VETERINARIO");
        assertThat(saved.getAccion()).isEqualTo(AccionAuditoria.READ);
        assertThat(saved.getEntidad()).isEqualTo("Registro");
        assertThat(saved.getEntidadId()).isEqualTo(42L);
        assertThat(saved.getEndpoint()).isEqualTo("RegistroController.findById");
        assertThat(saved.getDetalle()).isNull();
    }
}
