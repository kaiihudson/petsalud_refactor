package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.RegistroRequest;
import com.duoc.petsalud_backend.dto.response.RegistroResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.CitaService;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.RegistroService;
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
@RequestMapping("/api/registros")
@Tag(name = "Registros", description = "Historiales clínicos de las citas")
public class RegistroController {

    private final RegistroService registroService;
    private final CitaService citaService;
    private final MascotaService mascotaService;

    public RegistroController(RegistroService registroService, CitaService citaService,
                              MascotaService mascotaService) {
        this.registroService = registroService;
        this.citaService = citaService;
        this.mascotaService = mascotaService;
    }

    @GetMapping
    @Operation(summary = "Listar registros",
            description = "Historiales clínicos: solo VETERINARIO/VET_TECNICO ven los suyos "
                    + "y CLIENTE los de sus propias mascotas. El resto de roles recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<RegistroResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Registro> registros;
        if (isClinical(caller)) {
            registros = registroService.findByTrabajadorId(caller.getId());
        } else if (caller.getRol() == Rol.CLIENTE) {
            registros = registroService.findByMascotaPropietarioId(caller.getId());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver registros");
        }
        return toCollection(registros);
    }

    @GetMapping("/cita/{citaId}")
    @Operation(summary = "Obtener registro por cita",
            description = "Solo el trabajador clínico asignado y el dueño de la mascota. "
                    + "El resto de roles recibe 403.")
    public ResponseEntity<EntityModel<RegistroResponse>> findByCita(@PathVariable long citaId,
                                                                     @AuthenticationPrincipal UsuarioDetails principal) {
        Cita cita = citaService.findById(citaId);
        if (!canView(cita, principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este registro");
        }
        Registro registro = registroService.findByCitaId(citaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La cita no tiene registro"));
        return ResponseEntity.ok(toModel(registro));
    }

    @GetMapping("/mascota/{mascotaId}")
    @Operation(summary = "Listar registros por mascota",
            description = "VETERINARIO/VET_TECNICO solo ven los que ellos registraron; "
                    + "CLIENTE solo los de sus propias mascotas. El resto recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<RegistroResponse>>> findByMascota(
            @PathVariable long mascotaId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Registro> registros;
        if (isClinical(caller)) {
            registros = registroService.findByMascotaId(mascotaId).stream()
                    .filter(r -> r.getTrabajador().getId() == caller.getId()).toList();
        } else if (caller.getRol() == Rol.CLIENTE) {
            if (!ownsMascota(caller, mascotaId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Solo puedes consultar registros de tus propias mascotas");
            }
            registros = registroService.findByMascotaId(mascotaId);
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver registros");
        }
        return toCollection(registros);
    }

    @GetMapping("/trabajador/{trabajadorId}")
    @Operation(summary = "Listar registros por trabajador",
            description = "VETERINARIO/VET_TECNICO solo pueden consultar los suyos; "
                    + "CLIENTE solo los de sus propias mascotas. El resto recibe 403.")
    public ResponseEntity<CollectionModel<EntityModel<RegistroResponse>>> findByTrabajador(
            @PathVariable long trabajadorId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Registro> registros;
        if (isClinical(caller)) {
            if (trabajadorId != caller.getId()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Solo puedes consultar tus propios registros");
            }
            registros = registroService.findByTrabajadorId(trabajadorId);
        } else if (caller.getRol() == Rol.CLIENTE) {
            registros = registroService.findByMascotaPropietarioId(caller.getId()).stream()
                    .filter(r -> r.getTrabajador().getId() == trabajadorId).toList();
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver registros");
        }
        return toCollection(registros);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener registro",
            description = "Solo el trabajador clínico asignado y el dueño de la mascota. "
                    + "El resto de roles recibe 403.")
    public ResponseEntity<EntityModel<RegistroResponse>> findById(@PathVariable long id,
                                                                  @AuthenticationPrincipal UsuarioDetails principal) {
        Registro registro = registroService.findById(id);
        if (!canView(registro.getCita(), principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver este registro");
        }
        return ResponseEntity.ok(toModel(registro));
    }

    @PostMapping
    @Operation(summary = "Crear registro",
            description = "Solo el trabajador clínico asignado a la cita (VETERINARIO/VET_TECNICO). "
                    + "La cita debe estar en estado CONFIRMADA. Mascota y trabajador se toman de la cita.")
    public ResponseEntity<EntityModel<RegistroResponse>> create(@RequestBody RegistroRequest request,
                                                                @AuthenticationPrincipal UsuarioDetails principal) {
        Cita cita = citaService.findById(request.citaId());
        Usuario caller = principal.getUsuario();
        if (!canAttend(cita, caller)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el trabajador clínico asignado puede crear el registro");
        }
        Registro registro = Registro.builder()
                .diagnostico(request.diagnostico())
                .prognosis(request.prognosis())
                .proximaConsulta(request.proximaConsulta())
                .cita(Cita.builder().id(request.citaId()).build())
                .build();
        Registro saved = registroService.save(registro);
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar registro",
            description = "Solo el trabajador clínico asignado a la cita (VETERINARIO/VET_TECNICO). "
                    + "Modifica diagnóstico, prognosis y próxima consulta.")
    public ResponseEntity<EntityModel<RegistroResponse>> update(@PathVariable long id,
                                                                @RequestBody RegistroRequest request,
                                                                @AuthenticationPrincipal UsuarioDetails principal) {
        Registro registro = registroService.findById(id);
        Usuario caller = principal.getUsuario();
        if (!canAttend(registro.getCita(), caller)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo el trabajador clínico asignado puede editar este registro");
        }
        registro.setDiagnostico(request.diagnostico());
        registro.setPrognosis(request.prognosis());
        registro.setProximaConsulta(request.proximaConsulta());
        Registro saved = registroService.save(registro);
        return ResponseEntity.ok(toModel(saved));
    }

    private boolean isClinical(Usuario caller) {
        return caller.getRol() == Rol.VETERINARIO || caller.getRol() == Rol.VET_TECNICO;
    }

    private boolean canAttend(Cita cita, Usuario caller) {
        return isClinical(caller) && cita.getTrabajador().getId() == caller.getId();
    }

    private boolean ownsMascota(Usuario caller, long mascotaId) {
        return mascotaService.findById(mascotaId).getPropietario().getId() == caller.getId();
    }

    private boolean canView(Cita cita, Usuario caller) {
        return canAttend(cita, caller)
                || cita.getMascota().getPropietario().getId() == caller.getId();
    }

    private EntityModel<RegistroResponse> toModel(Registro r) {
        return EntityModel.of(RegistroResponse.from(r),
                linkTo(methodOn(RegistroController.class).findById(r.getId(), null)).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<RegistroResponse>>> toCollection(List<Registro> registros) {
        List<EntityModel<RegistroResponse>> models = registros.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
