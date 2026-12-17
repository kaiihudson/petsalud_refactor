package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.MascotaRequest;
import com.duoc.petsalud_backend.dto.response.MascotaResponse;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.MascotaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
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
@RequestMapping("/api/mascotas")
@Tag(name = "Mascotas", description = "Gestión de mascotas y sus propietarios")
public class MascotaController {

    private static final Set<Rol> PET_STAFF = Set.of(
            Rol.VETERINARIO, Rol.VET_TECNICO, Rol.PELUQUERO, Rol.ATENCION_CLIENTE);

    private final MascotaService mascotaService;
    private final RolHierarchy rolHierarchy;

    public MascotaController(MascotaService mascotaService, RolHierarchy rolHierarchy) {
        this.mascotaService = mascotaService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @Operation(summary = "Listar mascotas",
            description = "GTE/administradores y staff que atiende mascotas "
                    + "(VETERINARIO, VET_TECNICO, PELUQUERO, ATENCION_CLIENTE) ven todas; "
                    + "el resto de usuarios solo ve las mascotas de las que es propietario.")
    public ResponseEntity<CollectionModel<EntityModel<MascotaResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Mascota> mascotas = seesAll(caller)
                ? mascotaService.findAll()
                : mascotaService.findByPropietarioId(caller.getId());
        List<EntityModel<MascotaResponse>> models = mascotas.stream()
                .map(m -> EntityModel.of(MascotaResponse.from(m),
                        linkTo(methodOn(MascotaController.class).findById(m.getId(), null)).withSelfRel()))
                .toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener mascota",
            description = "El propietario, staff que atiende mascotas y GTE/administradores pueden ver la mascota.")
    public ResponseEntity<EntityModel<MascotaResponse>> findById(@PathVariable long id,
                                                                 @AuthenticationPrincipal UsuarioDetails principal) {
        Mascota mascota = mascotaService.findById(id);
        if (!canAccess(mascota, principal)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver esta mascota");
        }
        EntityModel<MascotaResponse> model = EntityModel.of(MascotaResponse.from(mascota),
                linkTo(methodOn(MascotaController.class).findById(id, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @PostMapping
    @Operation(summary = "Registrar mascota",
            description = "Cualquier usuario autenticado puede registrar una mascota "
                    + "a su propio nombre (el propietario es siempre el usuario autenticado).")
    public ResponseEntity<EntityModel<MascotaResponse>> create(@RequestBody MascotaRequest request,
                                                               @AuthenticationPrincipal UsuarioDetails principal) {
        validateRequired(request.nombre(), request.especie());
        Mascota mascota = Mascota.builder()
                .nombre(request.nombre())
                .especie(request.especie())
                .raza(request.raza())
                .sexo(request.sexo())
                .observaciones(request.observaciones())
                .propietario(principal.getUsuario())
                .build();
        Mascota saved = mascotaService.save(mascota);
        EntityModel<MascotaResponse> model = EntityModel.of(MascotaResponse.from(saved),
                linkTo(methodOn(MascotaController.class).create(null, null)).withSelfRel());
        return ResponseEntity.status(HttpStatus.CREATED).body(model);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar mascota",
            description = "El propietario, staff que atiende mascotas y GTE/administradores pueden modificar la mascota.")
    public ResponseEntity<EntityModel<MascotaResponse>> update(@PathVariable long id,
                                                               @RequestBody MascotaRequest request,
                                                               @AuthenticationPrincipal UsuarioDetails principal) {
        Mascota mascota = mascotaService.findById(id);
        if (!canAccess(mascota, principal)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para editar esta mascota");
        }
        mascota.setNombre(request.nombre());
        mascota.setEspecie(request.especie());
        mascota.setRaza(request.raza());
        mascota.setSexo(request.sexo());
        mascota.setObservaciones(request.observaciones());
        Mascota saved = mascotaService.save(mascota);
        EntityModel<MascotaResponse> model = EntityModel.of(MascotaResponse.from(saved),
                linkTo(methodOn(MascotaController.class).update(id, null, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Operation(summary = "Eliminar mascota",
            description = "Solo ADMINISTRADOR puede eliminar una mascota (soft delete: activo=false).")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        mascotaService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private boolean seesAll(Usuario caller) {
        return rolHierarchy.isGteOrAbove(caller.getRol()) || PET_STAFF.contains(caller.getRol());
    }

    private boolean canAccess(Mascota mascota, UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        return mascota.getPropietario().getId() == caller.getId() || seesAll(caller);
    }

    private void validateRequired(String... fields) {
        for (String field : fields) {
            if (field == null || field.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los campos nombre y especie son obligatorios");
            }
        }
    }
}
