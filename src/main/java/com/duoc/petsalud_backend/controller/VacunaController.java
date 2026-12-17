package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.VacunaRequest;
import com.duoc.petsalud_backend.dto.response.VacunaResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Vacuna;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.VacunaService;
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
@RequestMapping("/api/vacunas")
@Tag(name = "Vacunas", description = "Historial de vacunación de las mascotas")
public class VacunaController {

    private final VacunaService vacunaService;
    private final MascotaService mascotaService;

    public VacunaController(VacunaService vacunaService, MascotaService mascotaService) {
        this.vacunaService = vacunaService;
        this.mascotaService = mascotaService;
    }

    @GetMapping
    @Operation(summary = "Listar vacunas",
            description = "VETERINARIO/VET_TECNICO ven todas; CLIENTE solo las de sus mascotas. "
                    + "El resto de roles recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<VacunaResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Vacuna> vacunas;
        if (isClinical(caller)) {
            vacunas = vacunaService.findAll();
        } else if (caller.getRol() == Rol.CLIENTE) {
            vacunas = vacunaService.findByMascotaPropietarioId(caller.getId());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver vacunas");
        }
        return toCollection(vacunas);
    }

    @GetMapping("/mascota/{mascotaId}")
    @Operation(summary = "Listar vacunas por mascota",
            description = "VETERINARIO/VET_TECNICO ven todas las de la mascota; "
                    + "CLIENTE solo si es suya. El resto recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<VacunaResponse>>> findByMascota(
            @PathVariable long mascotaId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!isClinical(caller) && caller.getRol() == Rol.CLIENTE && !ownsMascota(caller, mascotaId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo puedes consultar vacunas de tus propias mascotas");
        }
        if (!isClinical(caller) && caller.getRol() != Rol.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver vacunas");
        }
        return toCollection(vacunaService.findByMascotaId(mascotaId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener vacuna",
            description = "VETERINARIO/VET_TECNICO o el dueño de la mascota. El resto recibe 403.")
    public ResponseEntity<EntityModel<VacunaResponse>> findById(@PathVariable long id,
                                                                @AuthenticationPrincipal UsuarioDetails principal) {
        Vacuna vacuna = vacunaService.findById(id);
        if (!canView(vacuna, principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver esta vacuna");
        }
        return ResponseEntity.ok(toModel(vacuna));
    }

    @PostMapping
    @Operation(summary = "Registrar vacuna",
            description = "Solo VETERINARIO/VET_TECNICO. Registra una vacuna aplicada en la cita indicada; "
                    + "la mascota se deriva de la cita.")
    public ResponseEntity<EntityModel<VacunaResponse>> create(@RequestBody VacunaRequest request,
                                                              @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isClinical(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el personal clínico puede registrar vacunas");
        }
        Vacuna vacuna = Vacuna.builder()
                .nombre(request.nombre())
                .fechaAplicacion(request.fechaAplicacion())
                .proximaDosis(request.proximaDosis())
                .cita(Cita.builder().id(request.citaId()).build())
                .build();
        Vacuna saved = vacunaService.save(vacuna);
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar vacuna",
            description = "Solo VETERINARIO/VET_TECNICO. Modifica nombre y fechas.")
    public ResponseEntity<EntityModel<VacunaResponse>> update(@PathVariable long id,
                                                              @RequestBody VacunaRequest request,
                                                              @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isClinical(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el personal clínico puede editar vacunas");
        }
        Vacuna vacuna = vacunaService.findById(id);
        vacuna.setNombre(request.nombre());
        vacuna.setFechaAplicacion(request.fechaAplicacion());
        vacuna.setProximaDosis(request.proximaDosis());
        Vacuna saved = vacunaService.save(vacuna);
        return ResponseEntity.ok(toModel(saved));
    }

    private boolean isClinical(Usuario caller) {
        return caller.getRol() == Rol.VETERINARIO || caller.getRol() == Rol.VET_TECNICO;
    }

    private boolean ownsMascota(Usuario caller, long mascotaId) {
        return mascotaService.findById(mascotaId).getPropietario().getId() == caller.getId();
    }

    private boolean canView(Vacuna vacuna, Usuario caller) {
        return isClinical(caller)
                || vacuna.getMascota().getPropietario().getId() == caller.getId();
    }

    private EntityModel<VacunaResponse> toModel(Vacuna v) {
        return EntityModel.of(VacunaResponse.from(v),
                linkTo(methodOn(VacunaController.class).findById(v.getId(), null)).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<VacunaResponse>>> toCollection(List<Vacuna> vacunas) {
        List<EntityModel<VacunaResponse>> models = vacunas.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
