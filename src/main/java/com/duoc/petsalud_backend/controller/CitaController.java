package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.CitaCreateRequest;
import com.duoc.petsalud_backend.dto.request.CitaEstadoRequest;
import com.duoc.petsalud_backend.dto.request.CitaUpdateRequest;
import com.duoc.petsalud_backend.dto.response.CitaResponse;
import com.duoc.petsalud_backend.dto.response.TrabajadorResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.CitaService;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.RegistroService;
import com.duoc.petsalud_backend.service.VacunaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/citas")
@Tag(name = "Citas", description = "Gestión de citas de mascotas")
public class CitaController {

    private final CitaService citaService;
    private final MascotaService mascotaService;
    private final VacunaService vacunaService;
    private final RegistroService registroService;
    private final RolHierarchy rolHierarchy;

    public CitaController(CitaService citaService, MascotaService mascotaService,
                          VacunaService vacunaService, RegistroService registroService,
                          RolHierarchy rolHierarchy) {
        this.citaService = citaService;
        this.mascotaService = mascotaService;
        this.vacunaService = vacunaService;
        this.registroService = registroService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @Operation(summary = "Listar citas",
            description = "GTE/administradores y RECEPCIONISTA ven todas las citas; "
                    + "el resto del staff solo ve las citas asignadas; "
                    + "CLIENTE solo ve las citas de sus propias mascotas.")
    public ResponseEntity<CollectionModel<EntityModel<CitaResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Cita> citas = seesAllCitas(caller) ? citaService.findAll() : visibleCitas(caller);
        return toCollection(citas);
    }

    @GetMapping("/estado/{estado}")
    @Operation(summary = "Listar citas por estado",
            description = "Filtra por estado de cita. GTE/administradores y RECEPCIONISTA ven todas; "
                    + "el resto del staff solo las asignadas; CLIENTE solo las de sus propias mascotas.")
    public ResponseEntity<CollectionModel<EntityModel<CitaResponse>>> findByEstado(
            @PathVariable EstadoCita estado,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Cita> citas = seesAllCitas(caller)
                ? citaService.findByEstado(estado)
                : visibleCitas(caller).stream().filter(c -> c.getEstado() == estado).toList();
        return toCollection(citas);
    }

    @GetMapping("/rango")
    @Operation(summary = "Listar citas por rango de horario",
            description = "Filtra citas con horario entre 'desde' y 'hasta' (ISO LocalDateTime, ambos obligatorios). "
                    + "CLIENTE solo ve las de sus propias mascotas.")
    public ResponseEntity<CollectionModel<EntityModel<CitaResponse>>> findByRango(
            @RequestParam LocalDateTime desde,
            @RequestParam LocalDateTime hasta,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Cita> citas = seesAllCitas(caller)
                ? citaService.findByHorarioBetween(desde, hasta)
                : visibleCitas(caller).stream()
                        .filter(c -> !c.getHorario().isBefore(desde) && !c.getHorario().isAfter(hasta))
                        .toList();
        return toCollection(citas);
    }

    @GetMapping("/mascota/{mascotaId}")
    @Operation(summary = "Listar citas por mascota",
            description = "GTE/administradores y RECEPCIONISTA ven todas; el resto del staff solo "
                    + "las asignadas a ellos; CLIENTE solo puede consultar citas de sus propias mascotas.")
    public ResponseEntity<CollectionModel<EntityModel<CitaResponse>>> findByMascota(
            @PathVariable long mascotaId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!seesAllCitas(caller) && !rolHierarchy.isStaff(caller.getRol())) {
            Mascota mascota = mascotaService.findById(mascotaId);
            if (mascota.getPropietario().getId() != caller.getId()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Solo puedes consultar citas de tus propias mascotas");
            }
        }
        List<Cita> citas = seesAllCitas(caller)
                ? citaService.findByMascotaId(mascotaId)
                : visibleCitas(caller).stream()
                        .filter(c -> c.getMascota().getId() == mascotaId).toList();
        return toCollection(citas);
    }

    @GetMapping("/trabajador/{trabajadorId}")
    @Operation(summary = "Listar citas por trabajador",
            description = "GTE/administradores y RECEPCIONISTA ven todas; el resto del staff solo "
                    + "las suyas; CLIENTE solo ve las citas de sus propias mascotas.")
    public ResponseEntity<CollectionModel<EntityModel<CitaResponse>>> findByTrabajador(
            @PathVariable long trabajadorId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Cita> citas = seesAllCitas(caller)
                ? citaService.findByTrabajadorId(trabajadorId)
                : visibleCitas(caller).stream()
                        .filter(c -> c.getTrabajador().getId() == trabajadorId).toList();
        return toCollection(citas);
    }

    private List<Cita> citasPropias(Usuario caller) {
        citaService.recordarCitasProximas(caller);
        vacunaService.recordarVacunasProximas(caller);
        registroService.recordarControlesProximos(caller);
        return citaService.findByMascotaPropietarioId(caller.getId());
    }

    private List<Cita> citasAsignadas(Usuario caller) {
        return citaService.findByTrabajadorId(caller.getId());
    }

    private List<Cita> visibleCitas(Usuario caller) {
        return rolHierarchy.isStaff(caller.getRol()) ? citasAsignadas(caller) : citasPropias(caller);
    }

    private boolean seesAllCitas(Usuario caller) {
        return rolHierarchy.isGteOrAbove(caller.getRol()) || caller.getRol() == Rol.RECEPCIONISTA;
    }

    private ResponseEntity<CollectionModel<EntityModel<CitaResponse>>> toCollection(List<Cita> citas) {
        List<EntityModel<CitaResponse>> models = citas.stream()
                .map(c -> EntityModel.of(CitaResponse.from(c),
                        linkTo(methodOn(CitaController.class).findById(c.getId(), null)).withSelfRel()))
                .toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }

    @GetMapping("/disponibilidad")
    @Operation(summary = "Consultar trabajadores disponibles",
            description = "Devuelve los trabajadores activos cuyo rol puede atender el tipo de servicio, "
                    + "dentro de su turno y sin citas solapadas en el horario indicado (cita de 30 min).")
    public ResponseEntity<CollectionModel<EntityModel<TrabajadorResponse>>> findDisponibles(
            @RequestParam ServiceType tipo,
            @RequestParam LocalDateTime horario) {
        List<EntityModel<TrabajadorResponse>> models = citaService.findDisponibles(tipo, horario).stream()
                .map(t -> EntityModel.of(TrabajadorResponse.from(t),
                        linkTo(methodOn(TrabajadorController.class).findById(t.getId(), null)).withSelfRel()))
                .toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener cita",
            description = "Visible para GTE/administradores, RECEPCIONISTA, "
                    + "el dueño de la mascota y el trabajador asignado.")
    public ResponseEntity<EntityModel<CitaResponse>> findById(@PathVariable long id,
                                                              @AuthenticationPrincipal UsuarioDetails principal) {
        Cita cita = citaService.findById(id);
        if (!canView(cita, principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver esta cita");
        }
        EntityModel<CitaResponse> model = EntityModel.of(CitaResponse.from(cita),
                linkTo(methodOn(CitaController.class).findById(id, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @PostMapping
    @Operation(summary = "Crear cita",
            description = "Cualquier usuario autenticado puede crear citas excepto INVENTARIO. "
                    + "CLIENTE solo puede crear citas para sus propias mascotas. "
                    + "El trabajador asignado debe tener un rol válido para el tipo de servicio, "
                    + "y la cita debe estar dentro de su turno y sin solapamientos.")
    public ResponseEntity<EntityModel<CitaResponse>> create(@RequestBody CitaCreateRequest request,
                                                            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (caller.getRol() == Rol.INVENTARIO) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El rol INVENTARIO no puede crear citas");
        }
        if (request.horario() == null || request.tipoServicio() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "horario y tipoServicio son obligatorios");
        }
        if (caller.getRol() == Rol.CLIENTE) {
            Mascota mascota = mascotaService.findById(request.mascotaId());
            if (mascota.getPropietario().getId() != caller.getId()) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Solo puedes crear citas para tus propias mascotas");
            }
        }
        Cita cita = Cita.builder()
                .motivo(request.motivo())
                .horario(request.horario())
                .tipo_servicio(request.tipoServicio())
                .mascota(Mascota.builder().id(request.mascotaId()).build())
                .trabajador(Trabajador.builder().id(request.trabajadorId()).build())
                .build();
        Cita saved = citaService.save(cita);
        EntityModel<CitaResponse> model = EntityModel.of(CitaResponse.from(saved),
                linkTo(methodOn(CitaController.class).findById(saved.getId(), null)).withSelfRel());
        return ResponseEntity.status(HttpStatus.CREATED).body(model);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar cita",
            description = "Solo GTE/administradores, RECEPCIONISTA o el trabajador asignado "
                    + "pueden modificar motivo, horario, tipo de servicio, mascota y trabajador. "
                    + "El trabajador asignado debe tener un rol válido para el tipo de servicio.")
    public ResponseEntity<EntityModel<CitaResponse>> update(@PathVariable long id,
                                                            @RequestBody CitaUpdateRequest request,
                                                            @AuthenticationPrincipal UsuarioDetails principal) {
        Cita cita = citaService.findById(id);
        Usuario caller = principal.getUsuario();
        if (!seesAllCitas(caller) && !isAssigned(cita, caller)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para editar esta cita");
        }
        if (request.horario() == null || request.tipoServicio() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "horario y tipoServicio son obligatorios");
        }
        cita.setMotivo(request.motivo());
        cita.setHorario(request.horario());
        cita.setTipo_servicio(request.tipoServicio());
        cita.setMascota(Mascota.builder().id(request.mascotaId()).build());
        cita.setTrabajador(Trabajador.builder().id(request.trabajadorId()).build());
        Cita saved = citaService.save(cita);
        EntityModel<CitaResponse> model = EntityModel.of(CitaResponse.from(saved),
                linkTo(methodOn(CitaController.class).update(id, null, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @PatchMapping("/{id}/estado")
    @Operation(summary = "Cambiar estado de cita",
            description = "GTE/administradores, RECEPCIONISTA y el trabajador asignado "
                    + "pueden aplicar cualquier transición válida. "
                    + "El dueño de la mascota solo puede cancelar (estado CANCELADA) sus propias citas.")
    public ResponseEntity<EntityModel<CitaResponse>> cambiarEstado(@PathVariable long id,
                                                                   @RequestBody CitaEstadoRequest request,
                                                                   @AuthenticationPrincipal UsuarioDetails principal) {
        if (request.estado() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El estado es obligatorio");
        }
        Cita cita = citaService.findById(id);
        Usuario caller = principal.getUsuario();
        boolean privilegiado = seesAllCitas(caller) || isAssigned(cita, caller);
        boolean duenoCancela = request.estado() == EstadoCita.CANCELADA && isOwner(cita, caller);
        if (!privilegiado && !duenoCancela) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para cambiar el estado de esta cita");
        }
        Cita saved = citaService.cambiarEstado(id, request.estado());
        EntityModel<CitaResponse> model = EntityModel.of(CitaResponse.from(saved),
                linkTo(methodOn(CitaController.class).findById(id, null)).withSelfRel());
        return ResponseEntity.ok(model);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancelar cita",
            description = "Equivale a cancelar: solo citas AGENDADA o CONFIRMADA pueden cancelarse; "
                    + "otros estados devuelven 409. Permitido para GTE/administradores, RECEPCIONISTA, "
                    + "el trabajador asignado y el dueño de la mascota.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        Cita cita = citaService.findById(id);
        Usuario caller = principal.getUsuario();
        if (!seesAllCitas(caller) && !isAssigned(cita, caller) && !isOwner(cita, caller)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para cancelar esta cita");
        }
        citaService.cancelar(id);
        return ResponseEntity.noContent().build();
    }

    private boolean isOwner(Cita cita, Usuario caller) {
        return cita.getMascota().getPropietario().getId() == caller.getId();
    }

    private boolean isAssigned(Cita cita, Usuario caller) {
        return cita.getTrabajador().getId() == caller.getId();
    }

    private boolean canView(Cita cita, Usuario caller) {
        return seesAllCitas(caller) || isOwner(cita, caller) || isAssigned(cita, caller);
    }
}
