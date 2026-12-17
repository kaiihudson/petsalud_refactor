package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.UsuarioCreateRequest;
import com.duoc.petsalud_backend.dto.response.UsuarioResponse;
import com.duoc.petsalud_backend.dto.request.UsuarioUpdateRequest;
import com.duoc.petsalud_backend.entity.AccionAuditoria;
import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.AuditoriaService;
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
@RequestMapping("/api/usuarios")
@Tag(name = "Usuarios", description = "Gestión de usuarios base (ADMINISTRADOR, GTE_GRAL, CLIENTE)")
public class UsuarioController {

    private static final Set<Rol> ROLES_BASE = Set.of(Rol.ADMINISTRADOR, Rol.GTE_GRAL, Rol.CLIENTE);

    private final UsuarioService usuarioService;
    private final RolHierarchy rolHierarchy;
    private final AuditoriaService auditoriaService;

    public UsuarioController(UsuarioService usuarioService, RolHierarchy rolHierarchy,
                             AuditoriaService auditoriaService) {
        this.usuarioService = usuarioService;
        this.rolHierarchy = rolHierarchy;
        this.auditoriaService = auditoriaService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL','GTE_SUCURSAL')")
    @Operation(summary = "Listar usuarios base",
            description = "Lista usuarios con rol ADMINISTRADOR, GTE_GRAL o CLIENTE "
                    + "(excluye trabajadores y gerentes).")
    public ResponseEntity<CollectionModel<EntityModel<UsuarioResponse>>> findAll() {
        List<EntityModel<UsuarioResponse>> models = usuarioService.findAll().stream()
                .filter(u -> !(u instanceof Trabajador) && !(u instanceof Gerente))
                .map(u -> EntityModel.of(UsuarioResponse.from(u),
                        linkTo(methodOn(UsuarioController.class).findById(u.getId(), null)).withSelfRel()))
                .toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener usuario base",
            description = "Cualquier usuario puede consultar su propio perfil. "
                    + "Otros usuarios requieren jerarquía superior (canManage).")
    public ResponseEntity<EntityModel<UsuarioResponse>> findById(@PathVariable long id,
                                                                 @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario usuario = findBaseUsuario(id);
        boolean self = usuario.getId() == principal.getUsuario().getId();
        if (!self && !rolHierarchy.canManage(principal.getUsuario().getRol(), usuario.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este usuario");
        }
        EntityModel<UsuarioResponse> model = EntityModel.of(UsuarioResponse.from(usuario),
                linkTo(methodOn(UsuarioController.class).findById(id, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL','GTE_SUCURSAL')")
    @Operation(summary = "Crear usuario base",
            description = "Crea un usuario con rol ADMINISTRADOR, GTE_GRAL o CLIENTE. "
                    + "ADMINISTRADOR crea cualquiera; GTE_GRAL crea cualquier rol no-admin; "
                    + "GTE_SUCURSAL solo puede crear CLIENTE.")
    public ResponseEntity<EntityModel<UsuarioResponse>> create(@RequestBody UsuarioCreateRequest request,
                                                  @AuthenticationPrincipal UsuarioDetails principal) {
        validateRequired(request.email(), request.password(), request.nombre(), request.apellido());
        if (request.rol() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rol es obligatorio");
        }
        if (!ROLES_BASE.contains(request.rol())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Rol no válido para usuario base: " + request.rol());
        }
        Rol caller = principal.getUsuario().getRol();
        if (!rolHierarchy.canCreate(caller, request.rol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No puedes crear usuarios con ese rol");
        }
        if (usuarioService.findByEmail(request.email()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está registrado");
        }
        Usuario usuario = Usuario.builder()
                .rol(request.rol())
                .password(request.password())
                .nombre(request.nombre())
                .apellido(request.apellido())
                .telefono(request.telefono())
                .direccion(request.direccion())
                .build();
        Usuario saved = usuarioService.save(usuario);
        EntityModel<UsuarioResponse> model = EntityModel.of(UsuarioResponse.from(saved),
                linkTo(methodOn(UsuarioController.class).create(null, null)).withSelfRel());
        return ResponseEntity.status(HttpStatus.CREATED).body(model);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar usuario base",
            description = "Un usuario puede editar su propio perfil (sin rol ni email). "
                    + "GTE/administradores pueden editar usuarios de menor jerarquía.")
    public ResponseEntity<EntityModel<UsuarioResponse>> update(@PathVariable long id,
                                                  @RequestBody UsuarioUpdateRequest request,
                                                  @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario usuario = findBaseUsuario(id);
        boolean self = usuario.getId() == principal.getUsuario().getId();
        if (!self && !rolHierarchy.canManage(principal.getUsuario().getRol(), usuario.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para editar este usuario");
        }
        applyProfileFields(usuario, request.password(), request.nombre(), request.apellido(),
                request.telefono(), request.direccion());
        Usuario saved = usuarioService.save(usuario);
        EntityModel<UsuarioResponse> model = EntityModel.of(UsuarioResponse.from(saved),
                linkTo(methodOn(UsuarioController.class).update(id, null, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR','GTE_GRAL')")
    @Operation(summary = "Desactivar usuario base (soft delete)",
            description = "Solo ADMINISTRADOR y GTE_GRAL pueden desactivar usuarios de menor jerarquía.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario usuario = findBaseUsuario(id);
        if (!rolHierarchy.canDelete(principal.getUsuario().getRol(), usuario.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para eliminar este usuario");
        }
        usuarioService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/anonimizar")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Anonimizar usuario (derecho al olvido)",
            description = "Solo ADMINISTRADOR. Borra todos los datos personales del usuario "
                    + "(email, nombre, teléfono, dirección, contraseña) y lo desactiva. "
                    + "Las mascotas y registros clínicos se conservan.")
    public ResponseEntity<Void> anonimizar(@PathVariable long id,
                                           @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario usuario = findBaseUsuario(id);
        if (usuario.getId() == principal.getUsuario().getId()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No puedes anonimizar tu propia cuenta");
        }
        usuarioService.anonimizar(id);
        auditoriaService.registrar(principal.getUsuario().getId(),
                principal.getUsuario().getRol().name(), AccionAuditoria.DELETE,
                "Usuario", id, "UsuarioController.anonimizar",
                "Anonimización por derecho al olvido");
        return ResponseEntity.noContent().build();
    }

    private Usuario findBaseUsuario(long id) {
        Usuario usuario = usuarioService.findById(id);
        if (usuario instanceof Trabajador || usuario instanceof Gerente) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este usuario es de otro tipo; usa el endpoint correspondiente");
        }
        return usuario;
    }

    private void applyProfileFields(Usuario usuario, String password, String nombre,
                                    String apellido, String telefono, String direccion) {
        usuario.setPassword(password);
        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setTelefono(telefono);
        usuario.setDireccion(direccion);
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
