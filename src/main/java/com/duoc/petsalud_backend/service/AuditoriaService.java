package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.AccionAuditoria;
import com.duoc.petsalud_backend.entity.Auditoria;
import com.duoc.petsalud_backend.repository.AuditoriaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@Transactional(readOnly = true)
public class AuditoriaService {

    private final AuditoriaRepository auditoriaRepository;
    private final Clock clock;

    public AuditoriaService(AuditoriaRepository auditoriaRepository, Clock clock) {
        this.auditoriaRepository = auditoriaRepository;
        this.clock = clock;
    }

    @Transactional
    public void registrar(Long usuarioId, String rol, AccionAuditoria accion,
                          String entidad, Long entidadId, String endpoint, String detalle) {
        auditoriaRepository.save(Auditoria.builder()
                .fecha(LocalDateTime.now(clock))
                .usuarioId(usuarioId)
                .rol(rol)
                .accion(accion)
                .entidad(entidad)
                .entidadId(entidadId)
                .endpoint(endpoint)
                .detalle(detalle)
                .build());
    }
}
