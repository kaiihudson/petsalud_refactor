package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.TrabajadorCreateRequest;
import com.duoc.petsalud_backend.dto.response.TrabajadorResponse;
import com.duoc.petsalud_backend.dto.request.TrabajadorUpdateRequest;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.TrabajadorService;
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
import java.util.Set;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/trabajadores")
@Tag(name = "Trabajadores", description = "Gestión de trabajadores (roles de staff)")
public class TrabajadorController {

    private static final Set<Rol> ROLES_STAFF = Set.of(
            Rol.VETERINARIO, Rol.VET_TECNICO, Rol.RECEPCIONISTA,
            Rol.INVENTARIO, Rol.PELUQUERO, Rol.ATENCION_CLIENTE);

    private final TrabajadorService trabajadorService;
    private final RolHierarchy rolHierarchy;
    private final UsuarioService usuarioService;

    public TrabajadorController(TrabajadorService trabajadorService, RolHierarchy rolHierarchy,
                                UsuarioService usuarioService) {
        this.trabajadorService = trabajadorService;
        this.rolHierarchy = rolHierarchy;
        this.usuarioService = usuarioService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL','GTE_SUCURSAL')")
    @Operation(summary = "Listar trabajadores",
            description = "Lista todos los trabajadores (roles de staff).")
    public ResponseEntity<CollectionModel<EntityModel<TrabajadorResponse>>> findAll() {
        List<EntityModel<TrabajadorResponse>> models = trabajadorService.findAll().stream()
                .map(t -> EntityModel.of(TrabajadorResponse.from(t),
                        linkTo(methodOn(TrabajadorController.class).findById(t.getId(), null)).withSelfRel()))
                .toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener trabajador",
            description = "Un trabajador puede consultar su propio perfil. "
                    + "Otros usuarios requieren jerarquía superior (canManage).")
    public ResponseEntity<EntityModel<TrabajadorResponse>> findById(@PathVariable long id,
                                                                    @AuthenticationPrincipal UsuarioDetails principal) {
        Trabajador trabajador = trabajadorService.findById(id);
        boolean self = trabajador.getId() == principal.getUsuario().getId();
        if (!self && !rolHierarchy.canManage(principal.getUsuario().getRol(), trabajador.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este usuario");
        }
        EntityModel<TrabajadorResponse> model = EntityModel.of(TrabajadorResponse.from(trabajador),
                linkTo(methodOn(TrabajadorController.class).findById(id, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL','GTE_SUCURSAL')")
    @Operation(summary = "Crear trabajador",
            description = "Crea un trabajador con rol de staff (VETERINARIO, VET_TECNICO, RECEPCIONISTA, "
                    + "INVENTARIO, PELUQUERO, ATENCION_CLIENTE). Respeta la jerarquía de roles.")
    public ResponseEntity<EntityModel<TrabajadorResponse>> create(@RequestBody TrabajadorCreateRequest request,
                                                     @AuthenticationPrincipal UsuarioDetails principal) {
        validateRequired(request.email(), request.password(), request.nombre(), request.apellido());
        if (request.rol() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol es obligatorio");
        }
        if (!ROLES_STAFF.contains(request.rol())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Rol no válido para trabajador: " + request.rol());
        }
        Rol caller = principal.getUsuario().getRol();
        if (!rolHierarchy.canCreate(caller, request.rol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No puedes crear usuarios con ese rol");
        }
        if (usuarioService.findByEmail(request.email()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado");
        }
        Trabajador trabajador = Trabajador.builder()
                .rol(request.rol())
                .password(request.password())
                .nombre(request.nombre())
                .apellido(request.apellido())
                .telefono(request.telefono())
                .direccion(request.direccion())
                .inicioTurno(request.inicioTurno())
                .finTurno(request.finTurno())
                .build();
        Trabajador saved = trabajadorService.save(trabajador);
        EntityModel<TrabajadorResponse> model = EntityModel.of(TrabajadorResponse.from(saved),
                linkTo(methodOn(TrabajadorController.class).create(null, null)).withSelfRel());
        return ResponseEntity.status(HttpStatus.CREATED).body(model);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar trabajador",
            description = "Un trabajador puede editar su propio perfil (sin rol, email ni turno). "
                    + "GTE/administradores pueden editar trabajadores de menor jerarquía.")
    public ResponseEntity<EntityModel<TrabajadorResponse>> update(@PathVariable long id,
                                                     @RequestBody TrabajadorUpdateRequest request,
                                                     @AuthenticationPrincipal UsuarioDetails principal) {
        Trabajador trabajador = trabajadorService.findById(id);
        boolean self = trabajador.getId() == principal.getUsuario().getId();
        if (!self && !rolHierarchy.canManage(principal.getUsuario().getRol(), trabajador.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para editar este usuario");
        }
        trabajador.setPassword(request.password());
        trabajador.setNombre(request.nombre());
        trabajador.setApellido(request.apellido());
        trabajador.setTelefono(request.telefono());
        trabajador.setDireccion(request.direccion());
        if (!self) {
            trabajador.setInicioTurno(request.inicioTurno());
            trabajador.setFinTurno(request.finTurno());
        }
        Trabajador saved = trabajadorService.save(trabajador);
        EntityModel<TrabajadorResponse> model = EntityModel.of(TrabajadorResponse.from(saved),
                linkTo(methodOn(TrabajadorController.class).update(id, null, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL')")
    @Operation(summary = "Desactivar trabajador (soft delete)",
            description = "Solo ADMINISTRADOR y GTE_GRAL pueden desactivar trabajadores.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        Trabajador trabajador = trabajadorService.findById(id);
        if (!rolHierarchy.canDelete(principal.getUsuario().getRol(), trabajador.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para eliminar este usuario");
        }
        trabajadorService.deleteById(id);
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
