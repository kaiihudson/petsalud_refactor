package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.TratamientoRequest;
import com.duoc.petsalud_backend.dto.response.TratamientoResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Tratamiento;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.TratamientoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/tratamientos")
@Tag(name = "Tratamientos", description = "Historial de tratamientos de las mascotas")
public class TratamientoController {

    private final TratamientoService tratamientoService;
    private final MascotaService mascotaService;

    public TratamientoController(TratamientoService tratamientoService, MascotaService mascotaService) {
        this.tratamientoService = tratamientoService;
        this.mascotaService = mascotaService;
    }

    @GetMapping
    @Operation(summary = "Listar tratamientos",
            description = "VETERINARIO/VET_TECNICO ven todos; CLIENTE solo los de sus mascotas. "
                    + "El resto de roles recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<TratamientoResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Tratamiento> tratamientos;
        if (isClinical(caller)) {
            tratamientos = tratamientoService.findAll();
        } else if (caller.getRol() == Rol.CLIENTE) {
            tratamientos = tratamientoService.findByMascotaPropietarioId(caller.getId());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver tratamientos");
        }
        return toCollection(tratamientos);
    }

    @GetMapping("/mascota/{mascotaId}")
    @Operation(summary = "Listar tratamientos por mascota",
            description = "VETERINARIO/VET_TECNICO ven todos los de la mascota; "
                    + "CLIENTE solo si es suya. El resto recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<TratamientoResponse>>> findByMascota(
            @PathVariable long mascotaId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!isClinical(caller) && caller.getRol() == Rol.CLIENTE && !ownsMascota(caller, mascotaId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo puedes consultar tratamientos de tus propias mascotas");
        }
        if (!isClinical(caller) && caller.getRol() != Rol.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver tratamientos");
        }
        return toCollection(tratamientoService.findByMascotaId(mascotaId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener tratamiento",
            description = "VETERINARIO/VET_TECNICO o el dueño de la mascota. El resto recibe 403.")
    public ResponseEntity<EntityModel<TratamientoResponse>> findById(@PathVariable long id,
                                                                     @AuthenticationPrincipal UsuarioDetails principal) {
        Tratamiento tratamiento = tratamientoService.findById(id);
        if (!canView(tratamiento, principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este tratamiento");
        }
        return ResponseEntity.ok(toModel(tratamiento));
    }

    @PostMapping
    @Operation(summary = "Registrar tratamiento",
            description = "Solo VETERINARIO/VET_TECNICO. Registra un tratamiento indicado en la cita; "
                    + "la mascota se deriva de la cita.")
    public ResponseEntity<EntityModel<TratamientoResponse>> create(@RequestBody TratamientoRequest request,
                                                                   @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isClinical(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el personal clínico puede registrar tratamientos");
        }
        Tratamiento tratamiento = Tratamiento.builder()
                .descripcion(request.descripcion())
                .fechaInicio(request.fechaInicio())
                .fechaFin(request.fechaFin())
                .cita(Cita.builder().id(request.citaId()).build())
                .build();
        Tratamiento saved = tratamientoService.save(tratamiento);
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar tratamiento",
            description = "Solo VETERINARIO/VET_TECNICO. Modifica descripción y fechas.")
    public ResponseEntity<EntityModel<TratamientoResponse>> update(@PathVariable long id,
                                                                   @RequestBody TratamientoRequest request,
                                                                   @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isClinical(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el personal clínico puede editar tratamientos");
        }
        Tratamiento tratamiento = tratamientoService.findById(id);
        tratamiento.setDescripcion(request.descripcion());
        tratamiento.setFechaInicio(request.fechaInicio());
        tratamiento.setFechaFin(request.fechaFin());
        Tratamiento saved = tratamientoService.save(tratamiento);
        return ResponseEntity.ok(toModel(saved));
    }

    private boolean isClinical(Usuario caller) {
        return caller.getRol() == Rol.VETERINARIO || caller.getRol() == Rol.VET_TECNICO;
    }

    private boolean ownsMascota(Usuario caller, long mascotaId) {
        return mascotaService.findById(mascotaId).getPropietario().getId() == caller.getId();
    }

    private boolean canView(Tratamiento tratamiento, Usuario caller) {
        return isClinical(caller)
                || tratamiento.getMascota().getPropietario().getId() == caller.getId();
    }

    private EntityModel<TratamientoResponse> toModel(Tratamiento t) {
        return EntityModel.of(TratamientoResponse.from(t),
                linkTo(methodOn(TratamientoController.class).findById(t.getId(), null)).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<TratamientoResponse>>> toCollection(List<Tratamiento> tratamientos) {
        List<EntityModel<TratamientoResponse>> models = tratamientos.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
