package com.duoc.petsalud_backend.dto.response;

import com.duoc.petsalud_backend.entity.Notificacion;
import com.duoc.petsalud_backend.entity.TipoNotificacion;

import java.time.LocalDateTime;

public record NotificacionResponse(
        long id,
        TipoNotificacion tipo,
        String mensaje,
        boolean leida,
        LocalDateTime createdAt
) {
    public static NotificacionResponse from(Notificacion n) {
        return new NotificacionResponse(n.getId(), n.getTipo(), n.getMensaje(), n.isLeida(), n.getCreatedAt());
    }
}
