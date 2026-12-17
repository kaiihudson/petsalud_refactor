package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.GerenteCreateRequest;
import com.duoc.petsalud_backend.dto.response.GerenteResponse;
import com.duoc.petsalud_backend.dto.request.GerenteUpdateRequest;
import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.GerenteService;
import com.duoc.petsalud_backend.service.UsuarioService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/gerentes")
@Tag(name = "Gerentes", description = "Gestión de gerentes de sucursal (rol GTE_SUCURSAL)")
public class GerenteController {

    private final GerenteService gerenteService;
    private final UsuarioService usuarioService;
    private final RolHierarchy rolHierarchy;

    public GerenteController(GerenteService gerenteService, UsuarioService usuarioService,
                             RolHierarchy rolHierarchy) {
        this.gerenteService = gerenteService;
        this.usuarioService = usuarioService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL')")
    @Operation(summary = "Listar gerentes de sucursal",
            description = "Lista todos los gerentes (rol GTE_SUCURSAL). "
                    + "Solo ADMINISTRADOR y GTE_GRAL pueden listar gerentes.")
    public ResponseEntity<CollectionModel<EntityModel<GerenteResponse>>> findAll() {
        List<EntityModel<GerenteResponse>> models = gerenteService.findAll().stream()
                .map(g -> EntityModel.of(GerenteResponse.from(g),
                        linkTo(methodOn(GerenteController.class).findById(g.getId(), null)).withSelfRel()))
                .toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener gerente de sucursal",
            description = "Un gerente puede consultar su propio perfil. "
                    + "Otros usuarios requieren jerarquía superior (canManage).")
    public ResponseEntity<EntityModel<GerenteResponse>> findById(@PathVariable long id,
                                                                 @AuthenticationPrincipal UsuarioDetails principal) {
        Gerente gerente = gerenteService.findById(id);
        boolean self = gerente.getId() == principal.getUsuario().getId();
        if (!self && !rolHierarchy.canManage(principal.getUsuario().getRol(), gerente.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este usuario");
        }
        EntityModel<GerenteResponse> model = EntityModel.of(GerenteResponse.from(gerente),
                linkTo(methodOn(GerenteController.class).findById(id, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL')")
    @Operation(summary = "Crear gerente de sucursal",
            description = "Crea un usuario con rol GTE_SUCURSAL asociado a una sucursal. "
                    + "Solo ADMINISTRADOR y GTE_GRAL pueden crear gerentes.")
    public ResponseEntity<EntityModel<GerenteResponse>> create(@RequestBody GerenteCreateRequest request,
                                                  @AuthenticationPrincipal UsuarioDetails principal) {
        validateRequired(request.email(), request.password(), request.nombre(), request.apellido());
        Rol caller = principal.getUsuario().getRol();
        if (!rolHierarchy.canCreate(caller, Rol.GTE_SUCURSAL)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No puedes crear gerentes de sucursal");
        }
        if (usuarioService.findByEmail(request.email()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado");
        }
        Gerente gerente = Gerente.builder()
                .rol(Rol.GTE_SUCURSAL)
                .password(request.password())
                .nombre(request.nombre())
                .apellido(request.apellido())
                .telefono(request.telefono())
                .direccion(request.direccion())
                .sucursal(Sucursal.builder().id(request.sucursalId()).build())
                .build();
        Gerente saved = gerenteService.save(gerente);
        EntityModel<GerenteResponse> model = EntityModel.of(GerenteResponse.from(saved),
                linkTo(methodOn(GerenteController.class).create(null, null)).withSelfRel());
        return ResponseEntity.status(HttpStatus.CREATED).body(model);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar gerente de sucursal",
            description = "Un gerente puede editar su propio perfil (sin rol, email ni sucursal). "
                    + "GTE/administradores pueden editar gerentes de menor jerarquía, incluida su sucursal.")
    public ResponseEntity<EntityModel<GerenteResponse>> update(@PathVariable long id,
                                                  @RequestBody GerenteUpdateRequest request,
                                                  @AuthenticationPrincipal UsuarioDetails principal) {
        Gerente gerente = gerenteService.findById(id);
        boolean self = gerente.getId() == principal.getUsuario().getId();
        if (!self && !rolHierarchy.canManage(principal.getUsuario().getRol(), gerente.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para editar este usuario");
        }
        gerente.setPassword(request.password());
        gerente.setNombre(request.nombre());
        gerente.setApellido(request.apellido());
        gerente.setTelefono(request.telefono());
        gerente.setDireccion(request.direccion());
        if (!self && request.sucursalId() != null) {
            gerente.setSucursal(Sucursal.builder().id(request.sucursalId()).build());
        }
        Gerente saved = gerenteService.save(gerente);
        EntityModel<GerenteResponse> model = EntityModel.of(GerenteResponse.from(saved),
                linkTo(methodOn(GerenteController.class).update(id, null, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL')")
    @Operation(summary = "Desactivar gerente de sucursal (soft delete)",
            description = "Solo ADMINISTRADOR y GTE_GRAL pueden desactivar gerentes de sucursal.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        Gerente gerente = gerenteService.findById(id);
        if (!rolHierarchy.canDelete(principal.getUsuario().getRol(), gerente.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para eliminar este usuario");
        }
        gerenteService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private void validateRequired(String email, String password, String nombre, String apellido) {
        if (email == null || email.isBlank()
                || password == null || password.isBlank()
                || nombre == null || nombre.isBlank()
                || apellido == null || apellido.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Email, password, nombre y apellido son obligatorios");
        }
    }
}
