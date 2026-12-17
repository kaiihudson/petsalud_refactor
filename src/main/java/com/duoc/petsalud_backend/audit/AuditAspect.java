package com.duoc.petsalud_backend.audit;

import com.duoc.petsalud_backend.entity.AccionAuditoria;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.AuditoriaService;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.server.ResponseStatusException;

import java.lang.reflect.Method;

@Aspect
@Component
@Slf4j
public class AuditAspect {

    private final AuditoriaService auditoriaService;

    public AuditAspect(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    @Around("execution(* com.duoc.petsalud_backend.controller.RegistroController.*(..)) || "
            + "execution(* com.duoc.petsalud_backend.controller.VacunaController.*(..)) || "
            + "execution(* com.duoc.petsalud_backend.controller.TratamientoController.*(..)) || "
            + "execution(* com.duoc.petsalud_backend.controller.ExamenLaboratorioController.*(..))")
    public Object audit(ProceedingJoinPoint pjp) throws Throwable {
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        String entidad = pjp.getSignature().getDeclaringType().getSimpleName().replace("Controller", "");
        String endpoint = entidad + "Controller." + method.getName();
        Long entidadId = firstIdArg(pjp.getArgs());

        try {
            Object result = pjp.proceed();
            registrar(accionFor(method), entidad, entidadId, endpoint, null);
            return result;
        } catch (ResponseStatusException e) {
            registrar(AccionAuditoria.DENIED, entidad, entidadId, endpoint,
                    "HTTP " + e.getStatusCode().value() + ": " + e.getReason());
            throw e;
        }
    }

    private void registrar(AccionAuditoria accion, String entidad, Long entidadId,
                           String endpoint, String detalle) {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            Long usuarioId = null;
            String rol = null;
            if (auth != null && auth.getPrincipal() instanceof UsuarioDetails details) {
                usuarioId = details.getUsuario().getId();
                rol = details.getUsuario().getRol().name();
            }
            auditoriaService.registrar(usuarioId, rol, accion, entidad, entidadId, endpoint, detalle);
        } catch (Exception e) {
            log.error("No se pudo registrar auditoría de {} {}: {}", accion, endpoint, e.getMessage());
        }
    }

    private AccionAuditoria accionFor(Method method) {
        if (method.isAnnotationPresent(PostMapping.class)) return AccionAuditoria.CREATE;
        if (method.isAnnotationPresent(PutMapping.class)) return AccionAuditoria.UPDATE;
        if (method.isAnnotationPresent(DeleteMapping.class)) return AccionAuditoria.DELETE;
        return AccionAuditoria.READ;
    }

    private Long firstIdArg(Object[] args) {
        for (Object arg : args) {
            if (arg instanceof Number n) {
                return n.longValue();
            }
        }
        return null;
    }
}
