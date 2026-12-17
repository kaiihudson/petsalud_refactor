package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.ProveedorRequest;
import com.duoc.petsalud_backend.dto.response.ProveedorResponse;
import com.duoc.petsalud_backend.entity.Proveedor;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.ProveedorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/proveedores")
@Tag(name = "Proveedores", description = "Proveedores de productos")
public class ProveedorController {

    private final ProveedorService proveedorService;
    private final RolHierarchy rolHierarchy;

    public ProveedorController(ProveedorService proveedorService, RolHierarchy rolHierarchy) {
        this.proveedorService = proveedorService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @Operation(summary = "Listar proveedores", description = "Cualquier usuario autenticado.")
    public ResponseEntity<CollectionModel<EntityModel<ProveedorResponse>>> findAll() {
        return toCollection(proveedorService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener proveedor", description = "Cualquier usuario autenticado.")
    public ResponseEntity<EntityModel<ProveedorResponse>> findById(@PathVariable long id) {
        return ResponseEntity.ok(toModel(proveedorService.findById(id)));
    }

    @PostMapping
    @Operation(summary = "Crear proveedor",
            description = "Solo GTE_SUCURSAL, GTE_GRAL y ADMINISTRADOR.")
    public ResponseEntity<EntityModel<ProveedorResponse>> create(@RequestBody ProveedorRequest request,
                                                                 @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        Proveedor saved = proveedorService.save(Proveedor.builder().nombre(request.nombre()).build());
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar proveedor",
            description = "Solo GTE_SUCURSAL, GTE_GRAL y ADMINISTRADOR.")
    public ResponseEntity<EntityModel<ProveedorResponse>> update(@PathVariable long id,
                                                                 @RequestBody ProveedorRequest request,
                                                                 @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        Proveedor proveedor = proveedorService.findById(id);
        proveedor.setNombre(request.nombre());
        return ResponseEntity.ok(toModel(proveedorService.save(proveedor)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar proveedor",
            description = "Solo GTE_SUCURSAL, GTE_GRAL y ADMINISTRADOR. Falla con 409 si tiene productos.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        proveedorService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private void requireGte(Usuario caller) {
        if (!rolHierarchy.isGteOrAbove(caller.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo GTE o administradores pueden gestionar proveedores");
        }
    }

    private EntityModel<ProveedorResponse> toModel(Proveedor p) {
        return EntityModel.of(ProveedorResponse.from(p),
                linkTo(methodOn(ProveedorController.class).findById(p.getId())).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<ProveedorResponse>>> toCollection(List<Proveedor> proveedores) {
        List<EntityModel<ProveedorResponse>> models = proveedores.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
