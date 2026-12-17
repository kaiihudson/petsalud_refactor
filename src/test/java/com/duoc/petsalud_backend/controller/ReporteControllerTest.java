package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.response.ReporteCitasResponse;
import com.duoc.petsalud_backend.dto.response.ReporteClinicoResponse;
import com.duoc.petsalud_backend.dto.response.ReporteProductoTopResponse;
import com.duoc.petsalud_backend.dto.response.ReporteStockResponse;
import com.duoc.petsalud_backend.dto.response.ReporteVentasResponse;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.ReporteService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ReporteController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class ReporteControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ReporteService reporteService;

    @MockitoBean
    JwtUtils jwtUtils;

    @MockitoBean
    UsuarioDetailService userDetailsService;

    private RequestPostProcessor asUser(Rol rol, long id) {
        Usuario u = Usuario.builder()
                .id(id).email(rol.name().toLowerCase() + id + "@test.cl").password("hash")
                .nombre("Nombre").apellido("Apellido").rol(rol).activo(true)
                .build();
        Authentication auth = new UsernamePasswordAuthenticationToken(
                new UsuarioDetails(u), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol.name())));
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(auth);
            return request;
        };
    }

    @Test
    void ventas_gte_200() throws Exception {
        when(reporteService.resumenVentas(null, null))
                .thenReturn(new ReporteVentasResponse(new BigDecimal("100"), 2, new BigDecimal("50")));

        mockMvc.perform(get("/api/reportes/ventas").with(asUser(Rol.GTE_GRAL, 40)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(100));
    }

    @Test
    void ventas_cliente_403() throws Exception {
        mockMvc.perform(get("/api/reportes/ventas").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void topProductos_gte_200() throws Exception {
        when(reporteService.topProductos(null, null, 10))
                .thenReturn(List.of(new ReporteProductoTopResponse(1, "Shampoo", 5)));

        mockMvc.perform(get("/api/reportes/ventas/top-productos").with(asUser(Rol.ADMINISTRADOR, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Shampoo"));
    }

    @Test
    void citas_gte_200() throws Exception {
        when(reporteService.resumenCitas(null, null))
                .thenReturn(new ReporteCitasResponse(3, Map.of(), Map.of()));

        mockMvc.perform(get("/api/reportes/citas").with(asUser(Rol.GTE_SUCURSAL, 41)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void stock_inventario_200() throws Exception {
        when(reporteService.stockBajo())
                .thenReturn(List.of(new ReporteStockResponse(1, "Collar", 2, 5, "Centro")));

        mockMvc.perform(get("/api/reportes/stock").with(asUser(Rol.INVENTARIO, 50)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Collar"));
    }

    @Test
    void stock_veterinario_403() throws Exception {
        mockMvc.perform(get("/api/reportes/stock").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isForbidden());
    }

    @Test
    void clinico_gte_200() throws Exception {
        when(reporteService.clinicoProximo()).thenReturn(new ReporteClinicoResponse(4, 2));

        mockMvc.perform(get("/api/reportes/clinico").with(asUser(Rol.GTE_GRAL, 40)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vacunasProximas").value(4))
                .andExpect(jsonPath("$.controlesProximos").value(2));
    }
}
