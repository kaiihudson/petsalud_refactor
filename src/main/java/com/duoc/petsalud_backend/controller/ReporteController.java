package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.response.ReporteCitasResponse;
import com.duoc.petsalud_backend.dto.response.ReporteClinicoResponse;
import com.duoc.petsalud_backend.dto.response.ReporteProductoTopResponse;
import com.duoc.petsalud_backend.dto.response.ReporteStockResponse;
import com.duoc.petsalud_backend.dto.response.ReporteVentasResponse;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.RolHierarchy;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.ReporteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController
@RequestMapping("/api/reportes")
@Tag(name = "Reportes", description = "Reportes agregados de ventas, citas, stock y clínica")
public class ReporteController {

    private final ReporteService reporteService;
    private final RolHierarchy rolHierarchy;

    public ReporteController(ReporteService reporteService, RolHierarchy rolHierarchy) {
        this.reporteService = reporteService;
        this.rolHierarchy = rolHierarchy;
    }

    @GetMapping("/ventas")
    @Operation(summary = "Resumen de ventas por período",
            description = "Total, cantidad y ticket promedio. 'desde'/'hasta' opcionales "
                    + "(default: últimos 30 días). Solo GTE+. Formato fecha: yyyy-MM-dd.")
    public ResponseEntity<ReporteVentasResponse> ventas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        return ResponseEntity.ok(reporteService.resumenVentas(desde, hasta));
    }

    @GetMapping("/ventas/top-productos")
    @Operation(summary = "Productos más vendidos por período",
            description = "Top N productos por cantidad vendida. 'limite' default 10. Solo GTE+.")
    public ResponseEntity<List<ReporteProductoTopResponse>> topProductos(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "10") int limite,
            @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        return ResponseEntity.ok(reporteService.topProductos(desde, hasta, limite));
    }

    @GetMapping("/citas")
    @Operation(summary = "Resumen de citas por período",
            description = "Total, conteo por estado y por tipo de servicio. Solo GTE+.")
    public ResponseEntity<ReporteCitasResponse> citas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        return ResponseEntity.ok(reporteService.resumenCitas(desde, hasta));
    }

    @GetMapping("/stock")
    @Operation(summary = "Productos con stock bajo",
            description = "Productos con stock menor o igual a su stock mínimo. GTE+ o INVENTARIO.")
    public ResponseEntity<List<ReporteStockResponse>> stock(
            @AuthenticationPrincipal UsuarioDetails principal) {
        Usuario caller = principal.getUsuario();
        if (!rolHierarchy.isGteOrAbove(caller.getRol()) && caller.getRol() != Rol.INVENTARIO) {
            throw new ResponseStatusException(FORBIDDEN, "No tienes permiso para ver este reporte");
        }
        return ResponseEntity.ok(reporteService.stockBajo());
    }

    @GetMapping("/clinico")
    @Operation(summary = "Próximos eventos clínicos",
            description = "Vacunas y controles médicos con fecha en los próximos 30 días. Solo GTE+.")
    public ResponseEntity<ReporteClinicoResponse> clinico(
            @AuthenticationPrincipal UsuarioDetails principal) {
        requireGte(principal.getUsuario());
        return ResponseEntity.ok(reporteService.clinicoProximo());
    }

    private void requireGte(Usuario caller) {
        if (!rolHierarchy.isGteOrAbove(caller.getRol())) {
            throw new ResponseStatusException(FORBIDDEN, "No tienes permiso para ver reportes");
        }
    }
}
