package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.NotificacionMasivaRequest;
import com.duoc.petsalud_backend.dto.response.NotificacionResponse;
import com.duoc.petsalud_backend.entity.Notificacion;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.NotificacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/notificaciones")
@Tag(name = "Notificaciones", description = "Notificaciones del usuario autenticado")
public class NotificacionController {

    private final NotificacionService notificacionService;
    private final RolHierarchy rolHierarchy;

    public NotificacionController(NotificacionService notificacionService, RolHierarchy rolHierarchy) {
        this.notificacionService = notificacionService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @Operation(summary = "Listar notificaciones",
            description = "Notificaciones del usuario autenticado, más recientes primero. "
                    + "Paginado con 'page' (0-based) y 'size' (default 20).")
    public ResponseEntity<PagedModel<EntityModel<NotificacionResponse>>> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        Page<Notificacion> result = notificacionService
                .findByUsuarioId(caller.getId(), PageRequest.of(page, size));
        List<EntityModel<NotificacionResponse>> models = result.getContent().stream()
                .map(this::toModel)
                .toList();
        PagedModel<EntityModel<NotificacionResponse>> paged = PagedModel.of(models,
                new PagedModel.PageMetadata(size, page, result.getTotalElements(), result.getTotalPages()));
        return ResponseEntity.ok(paged);
    }

    @PatchMapping("/leidas")
    @Operation(summary = "Marcar todas como leídas",
            description = "Marca todas las notificaciones no leídas del usuario autenticado.")
    public ResponseEntity<Void> marcarTodasLeidas(
            @AuthenticationPrincipal UsuarioDetails principal) {
        notificacionService.marcarTodasLeidas(principal.getUsuario().getId());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/leida")
    @Operation(summary = "Marcar notificación como leída",
            description = "Solo el destinatario puede marcar su notificación como leída.")
    public ResponseEntity<EntityModel<NotificacionResponse>> marcarLeida(
            @PathVariable long id,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Notificacion notificacion = notificacionService.marcarLeida(id, principal.getUsuario().getId());
        return ResponseEntity.ok(toModel(notificacion));
    }

    @PostMapping("/masiva")
    @Operation(summary = "Enviar promoción masiva",
            description = "Envía una notificación PROMOCION a todos los CLIENTE activos. "
                    + "Permitido para GTE+, RECEPCIONISTA y ATENCION_CLIENTE.")
    public ResponseEntity<java.util.Map<String, Integer>> enviarMasiva(
            @RequestBody NotificacionMasivaRequest request,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        Rol rol = caller.getRol();
        boolean permitido = rolHierarchy.isGteOrAbove(rol)
                || rol == Rol.RECEPCIONISTA || rol == Rol.ATENCION_CLIENTE;
        if (!permitido) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No tienes permiso para enviar promociones");
        }
        if (request.mensaje() == null || request.mensaje().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El mensaje es obligatorio");
        }
        int enviados = notificacionService.notificarMasiva(request.mensaje());
        return ResponseEntity.ok(java.util.Map.of("enviados", enviados));
    }

    private EntityModel<NotificacionResponse> toModel(Notificacion n) {
        return EntityModel.of(NotificacionResponse.from(n),
                linkTo(methodOn(NotificacionController.class).marcarLeida(n.getId(), null)).withSelfRel());
    }
}
