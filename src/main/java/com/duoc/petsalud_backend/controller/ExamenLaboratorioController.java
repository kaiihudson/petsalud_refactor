package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.ExamenLaboratorioRequest;
import com.duoc.petsalud_backend.dto.response.ExamenLaboratorioResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.ExamenLaboratorio;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.ExamenLaboratorioService;
import com.duoc.petsalud_backend.service.MascotaService;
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
@RequestMapping("/api/examenes")
@Tag(name = "Exámenes", description = "Resultados de laboratorio de las mascotas")
public class ExamenLaboratorioController {

    private final ExamenLaboratorioService examenService;
    private final MascotaService mascotaService;

    public ExamenLaboratorioController(ExamenLaboratorioService examenService, MascotaService mascotaService) {
        this.examenService = examenService;
        this.mascotaService = mascotaService;
    }

    @GetMapping
    @Operation(summary = "Listar exámenes",
            description = "VETERINARIO/VET_TECNICO ven todos; CLIENTE solo los de sus mascotas. "
                    + "El resto de roles recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<ExamenLaboratorioResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<ExamenLaboratorio> examenes;
        if (isClinical(caller)) {
            examenes = examenService.findAll();
        } else if (caller.getRol() == Rol.CLIENTE) {
            examenes = examenService.findByMascotaPropietarioId(caller.getId());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver exámenes");
        }
        return toCollection(examenes);
    }

    @GetMapping("/mascota/{mascotaId}")
    @Operation(summary = "Listar exámenes por mascota",
            description = "VETERINARIO/VET_TECNICO ven todos los de la mascota; "
                    + "CLIENTE solo si es suya. El resto recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<ExamenLaboratorioResponse>>> findByMascota(
            @PathVariable long mascotaId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!isClinical(caller) && caller.getRol() == Rol.CLIENTE && !ownsMascota(caller, mascotaId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo puedes consultar exámenes de tus propias mascotas");
        }
        if (!isClinical(caller) && caller.getRol() != Rol.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver exámenes");
        }
        return toCollection(examenService.findByMascotaId(mascotaId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener examen",
            description = "VETERINARIO/VET_TECNICO o el dueño de la mascota. El resto recibe 403.")
    public ResponseEntity<EntityModel<ExamenLaboratorioResponse>> findById(@PathVariable long id,
                                                                           @AuthenticationPrincipal UsuarioDetails principal) {
        ExamenLaboratorio examen = examenService.findById(id);
        if (!canView(examen, principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este examen");
        }
        return ResponseEntity.ok(toModel(examen));
    }

    @PostMapping
    @Operation(summary = "Registrar examen",
            description = "Solo VETERINARIO/VET_TECNICO. Registra un examen indicado en la cita; "
                    + "la mascota se deriva de la cita.")
    public ResponseEntity<EntityModel<ExamenLaboratorioResponse>> create(@RequestBody ExamenLaboratorioRequest request,
                                                                         @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isClinical(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el personal clínico puede registrar exámenes");
        }
        ExamenLaboratorio examen = ExamenLaboratorio.builder()
                .tipo(request.tipo())
                .resultado(request.resultado())
                .fecha(request.fecha())
                .cita(Cita.builder().id(request.citaId()).build())
                .build();
        ExamenLaboratorio saved = examenService.save(examen);
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar examen",
            description = "Solo VETERINARIO/VET_TECNICO. Modifica tipo, resultado y fecha.")
    public ResponseEntity<EntityModel<ExamenLaboratorioResponse>> update(@PathVariable long id,
                                                                         @RequestBody ExamenLaboratorioRequest request,
                                                                         @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isClinical(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el personal clínico puede editar exámenes");
        }
        ExamenLaboratorio examen = examenService.findById(id);
        examen.setTipo(request.tipo());
        examen.setResultado(request.resultado());
        examen.setFecha(request.fecha());
        ExamenLaboratorio saved = examenService.save(examen);
        return ResponseEntity.ok(toModel(saved));
    }

    private boolean isClinical(Usuario caller) {
        return caller.getRol() == Rol.VETERINARIO || caller.getRol() == Rol.VET_TECNICO;
    }

    private boolean ownsMascota(Usuario caller, long mascotaId) {
        return mascotaService.findById(mascotaId).getPropietario().getId() == caller.getId();
    }

    private boolean canView(ExamenLaboratorio examen, Usuario caller) {
        return isClinical(caller)
                || examen.getMascota().getPropietario().getId() == caller.getId();
    }

    private EntityModel<ExamenLaboratorioResponse> toModel(ExamenLaboratorio e) {
        return EntityModel.of(ExamenLaboratorioResponse.from(e),
                linkTo(methodOn(ExamenLaboratorioController.class).findById(e.getId(), null)).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<ExamenLaboratorioResponse>>> toCollection(List<ExamenLaboratorio> examenes) {
        List<EntityModel<ExamenLaboratorioResponse>> models = examenes.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
