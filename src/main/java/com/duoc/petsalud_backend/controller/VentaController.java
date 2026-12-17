package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.VentaRequest;
import com.duoc.petsalud_backend.dto.response.VentaResponse;
import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Venta;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.VentaService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/ventas")
@Tag(name = "Ventas", description = "Ventas de productos y servicios")
public class VentaController {

    private final VentaService ventaService;
    private final RolHierarchy rolHierarchy;

    public VentaController(VentaService ventaService, RolHierarchy rolHierarchy) {
        this.ventaService = ventaService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @Operation(summary = "Listar ventas",
            description = "Staff y GTE/administradores ven todas las ventas; "
                    + "CLIENTE solo ve sus propias compras.")
    public ResponseEntity<CollectionModel<EntityModel<VentaResponse>>> findAll(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        List<Venta> ventas = isStaffOrGte(caller)
                ? ventaService.findAll()
                : ventaService.findByClienteId(caller.getId());
        return toCollection(ventas);
    }

    @GetMapping("/cliente/{clienteId}")
    @Operation(summary = "Listar ventas por cliente",
            description = "Staff y GTE/administradores; CLIENTE solo puede consultar sus propias ventas.")
    public ResponseEntity<CollectionModel<EntityModel<VentaResponse>>> findByCliente(
            @PathVariable long clienteId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!isStaffOrGte(caller) && caller.getId() != clienteId) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo puedes consultar tus propias ventas");
        }
        return toCollection(ventaService.findByClienteId(clienteId));
    }

    @GetMapping("/registro/{registroId}")
    @Operation(summary = "Listar ventas por registro",
            description = "Solo staff y GTE/administradores.")
    public ResponseEntity<CollectionModel<EntityModel<VentaResponse>>> findByRegistro(
            @PathVariable long registroId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        if (!isStaffOrGte(principal.getUsuario())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver estas ventas");
        }
        return toCollection(ventaService.findByRegistroId(registroId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener venta",
            description = "Visible para el cliente, staff y GTE/administradores.")
    public ResponseEntity<EntityModel<VentaResponse>> findById(@PathVariable long id,
                                                               @AuthenticationPrincipal UsuarioDetails principal) {
        Venta venta = ventaService.findById(id);
        Usuario caller = principal.getUsuario();
        if (!isStaffOrGte(caller) && venta.getCliente().getId() != caller.getId()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver esta venta");
        }
        return ResponseEntity.ok(toModel(venta));
    }

    @PostMapping
    @Operation(summary = "Registrar venta",
            description = "Todo el staff puede registrar ventas excepto INVENTARIO, "
                    + "y GTE/administradores. Descuenta stock de cada producto; "
                    + "si el stock es insuficiente devuelve 409. El registro es opcional.")
    public ResponseEntity<EntityModel<VentaResponse>> create(@RequestBody VentaRequest request,
                                                            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!canSell(caller)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu rol no puede registrar ventas");
        }
        if (request.detalles() == null || request.detalles().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La venta debe tener al menos un detalle");
        }
        Venta venta = Venta.builder()
                .cliente(Usuario.builder().id(request.clienteId()).build())
                .registro(request.registroId() != null ? Registro.builder().id(request.registroId()).build() : null)
                .detalles(request.detalles().stream()
                        .map(d -> DetalleVenta.builder()
                                .cantidad(d.cantidad())
                                .precioUnitario(d.precioUnitario())
                                .producto(Producto.builder().id(d.productoId()).build())
                                .build())
                        .toList())
                .build();
        Venta saved = ventaService.save(venta);
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    private boolean isStaffOrGte(Usuario caller) {
        return rolHierarchy.isGteOrAbove(caller.getRol()) || rolHierarchy.isStaff(caller.getRol());
    }

    private boolean canSell(Usuario caller) {
        return rolHierarchy.isGteOrAbove(caller.getRol())
                || (rolHierarchy.isStaff(caller.getRol()) && caller.getRol() != Rol.INVENTARIO);
    }

    private EntityModel<VentaResponse> toModel(Venta v) {
        return EntityModel.of(VentaResponse.from(v),
                linkTo(methodOn(VentaController.class).findById(v.getId(), null)).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<VentaResponse>>> toCollection(List<Venta> ventas) {
        List<EntityModel<VentaResponse>> models = ventas.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
