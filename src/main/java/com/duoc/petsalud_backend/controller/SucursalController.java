package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.SucursalRequest;
import com.duoc.petsalud_backend.dto.response.SucursalResponse;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.SucursalService;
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
@RequestMapping("/api/sucursales")
@Tag(name = "Sucursales", description = "Sucursales de la clínica")
public class SucursalController {

    private final SucursalService sucursalService;

    public SucursalController(SucursalService sucursalService) {
        this.sucursalService = sucursalService;
    }

    @GetMapping
    @Operation(summary = "Listar sucursales", description = "Cualquier usuario autenticado.")
    public ResponseEntity<CollectionModel<EntityModel<SucursalResponse>>> findAll() {
        return toCollection(sucursalService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener sucursal", description = "Cualquier usuario autenticado.")
    public ResponseEntity<EntityModel<SucursalResponse>> findById(@PathVariable long id) {
        return ResponseEntity.ok(toModel(sucursalService.findById(id)));
    }

    @PostMapping
    @Operation(summary = "Crear sucursal", description = "Solo GTE_GRAL y ADMINISTRADOR.")
    public ResponseEntity<EntityModel<SucursalResponse>> create(@RequestBody SucursalRequest request,
                                                                @AuthenticationPrincipal UsuarioDetails principal) {
        requireAdminOrGteGral(principal.getUsuario());
        Sucursal saved = sucursalService.save(Sucursal.builder()
                .direccion(request.direccion()).build());
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar sucursal", description = "Solo GTE_GRAL y ADMINISTRADOR.")
    public ResponseEntity<EntityModel<SucursalResponse>> update(@PathVariable long id,
                                                                @RequestBody SucursalRequest request,
                                                                @AuthenticationPrincipal UsuarioDetails principal) {
        requireAdminOrGteGral(principal.getUsuario());
        Sucursal sucursal = sucursalService.findById(id);
        sucursal.setDireccion(request.direccion());
        return ResponseEntity.ok(toModel(sucursalService.save(sucursal)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar sucursal",
            description = "Solo GTE_GRAL y ADMINISTRADOR. Falla con 409 si tiene productos o gerentes.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        requireAdminOrGteGral(principal.getUsuario());
        sucursalService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private void requireAdminOrGteGral(Usuario caller) {
        Rol rol = caller.getRol();
        if (rol != Rol.ADMINISTRADOR && rol != Rol.GTE_GRAL) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo GTE_GRAL o ADMINISTRADOR pueden gestionar sucursales");
        }
    }

    private EntityModel<SucursalResponse> toModel(Sucursal s) {
        return EntityModel.of(SucursalResponse.from(s),
                linkTo(methodOn(SucursalController.class).findById(s.getId())).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<SucursalResponse>>> toCollection(List<Sucursal> sucursales) {
        List<EntityModel<SucursalResponse>> models = sucursales.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
