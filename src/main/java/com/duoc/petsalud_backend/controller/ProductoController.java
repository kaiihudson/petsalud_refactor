package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.ProductoRequest;
import com.duoc.petsalud_backend.dto.request.ProductoStockRequest;
import com.duoc.petsalud_backend.dto.response.ProductoResponse;
import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Proveedor;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.ProductoService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping("/api/productos")
@Tag(name = "Productos", description = "Catálogo de productos y control de stock")
public class ProductoController {

    private final ProductoService productoService;
    private final RolHierarchy rolHierarchy;

    public ProductoController(ProductoService productoService, RolHierarchy rolHierarchy) {
        this.productoService = productoService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping
    @Operation(summary = "Listar productos",
            description = "Solo staff y GTE/administradores. "
                    + "Filtros opcionales: categoria, sucursalId, proveedorId.")
    public ResponseEntity<CollectionModel<EntityModel<ProductoResponse>>> findAll(
            @RequestParam(required = false) CategoriaProducto categoria,
            @RequestParam(required = false) Long sucursalId,
            @RequestParam(required = false) Long proveedorId,
            @AuthenticationPrincipal UsuarioDetails principal) {
        requireStaffOrGte(principal.getUsuario());
        List<Producto> productos;
        if (categoria != null) {
            productos = productoService.findByCategoria(categoria);
        } else if (sucursalId != null) {
            productos = productoService.findBySucursalId(sucursalId);
        } else if (proveedorId != null) {
            productos = productoService.findByProveedorId(proveedorId);
        } else {
            productos = productoService.findAll();
        }
        return toCollection(productos);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener producto", description = "Solo staff y GTE/administradores.")
    public ResponseEntity<EntityModel<ProductoResponse>> findById(@PathVariable long id,
                                                                  @AuthenticationPrincipal UsuarioDetails principal) {
        requireStaffOrGte(principal.getUsuario());
        return ResponseEntity.ok(toModel(productoService.findById(id)));
    }

    @PostMapping
    @Operation(summary = "Crear producto",
            description = "INVENTARIO y GTE/administradores pueden crear productos.")
    public ResponseEntity<EntityModel<ProductoResponse>> create(@RequestBody ProductoRequest request,
                                                                 @AuthenticationPrincipal UsuarioDetails principal) {
        requireWrite(principal.getUsuario());
        Producto saved = productoService.save(toEntity(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(toModel(saved));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Actualizar producto",
            description = "INVENTARIO y GTE/administradores pueden modificar productos, incluido el stock.")
    public ResponseEntity<EntityModel<ProductoResponse>> update(@PathVariable long id,
                                                                @RequestBody ProductoRequest request,
                                                                @AuthenticationPrincipal UsuarioDetails principal) {
        requireWrite(principal.getUsuario());
        Producto producto = productoService.findById(id);
        applyRequest(producto, request);
        return ResponseEntity.ok(toModel(productoService.save(producto)));
    }

    @PatchMapping("/{id}/stock")
    @Operation(summary = "Ajustar stock",
            description = "INVENTARIO y GTE/administradores. cantidad es un delta (+/-); "
                    + "falla con 409 si el stock resultante sería negativo.")
    public ResponseEntity<EntityModel<ProductoResponse>> ajustarStock(@PathVariable long id,
                                                                      @RequestBody ProductoStockRequest request,
                                                                      @AuthenticationPrincipal UsuarioDetails principal) {
        requireWrite(principal.getUsuario());
        return ResponseEntity.ok(toModel(productoService.ajustarStock(id, request.cantidad())));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Eliminar producto",
            description = "Solo GTE_GRAL y ADMINISTRADOR. Falla con 409 si el producto tiene ventas.")
    public ResponseEntity<Void> delete(@PathVariable long id,
                                       @AuthenticationPrincipal UsuarioDetails principal) {
        Rol rol = principal.getUsuario().getRol();
        if (rol != Rol.ADMINISTRADOR && rol != Rol.GTE_GRAL) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo GTE_GRAL o ADMINISTRADOR pueden eliminar productos");
        }
        productoService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private void requireStaffOrGte(Usuario caller) {
        if (!rolHierarchy.isGteOrAbove(caller.getRol()) && !rolHierarchy.isStaff(caller.getRol())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes permiso para ver productos");
        }
    }

    private void requireWrite(Usuario caller) {
        if (!rolHierarchy.isGteOrAbove(caller.getRol()) && caller.getRol() != Rol.INVENTARIO) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu rol no puede modificar productos");
        }
    }

    private Producto toEntity(ProductoRequest request) {
        Producto producto = new Producto();
        applyRequest(producto, request);
        return producto;
    }

    private void applyRequest(Producto producto, ProductoRequest request) {
        producto.setNombre(request.nombre());
        producto.setStock(request.stock());
        producto.setStockMinimo(request.stockMinimo());
        producto.setPrecio(request.precio());
        producto.setDescripcion(request.descripcion());
        producto.setCategoria(request.categoria());
        producto.setProveedor(Proveedor.builder().id(request.proveedorId()).build());
        producto.setSucursal(Sucursal.builder().id(request.sucursalId()).build());
    }

    private EntityModel<ProductoResponse> toModel(Producto p) {
        return EntityModel.of(ProductoResponse.from(p),
                linkTo(methodOn(ProductoController.class).findById(p.getId(), null)).withSelfRel());
    }

    private ResponseEntity<CollectionModel<EntityModel<ProductoResponse>>> toCollection(List<Producto> productos) {
        List<EntityModel<ProductoResponse>> models = productos.stream().map(this::toModel).toList();
        return ResponseEntity.ok(CollectionModel.of(models));
    }
}
