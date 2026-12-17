package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.ServiceType;

import java.util.Map;

public record ReporteCitasResponse(
        long total,
        Map<EstadoCita, Long> porEstado,
        Map<ServiceType, Long> porTipo
) {
}
