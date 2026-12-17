package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.DetalleVentaRequest;
import com.duoc.petsalud_backend.dto.request.VentaRequest;
import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Venta;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.VentaService;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VentaController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class VentaControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    VentaService ventaService;

    @MockitoBean
    JwtUtils jwtUtils;

    @MockitoBean
    UsuarioDetailService userDetailsService;

    private Usuario usuario(Rol rol, long id) {
        return Usuario.builder()
                .id(id).email(rol.name().toLowerCase() + id + "@test.cl").password("hash")
                .nombre("Nombre").apellido("Apellido").rol(rol).activo(true)
                .build();
    }

    private Venta venta(long id, long clienteId) {
        DetalleVenta detalle = DetalleVenta.builder()
                .id(1).cantidad(2).precioUnitario(new BigDecimal("500"))
                .producto(Producto.builder().id(1).build())
                .build();
        return Venta.builder()
                .id(id).fecha(LocalDateTime.now()).total(new BigDecimal("1000"))
                .cliente(Usuario.builder().id(clienteId).build())
                .detalles(new ArrayList<>(List.of(detalle)))
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
    }

    private RequestPostProcessor asUser(Rol rol, long id) {
        Usuario u = usuario(rol, id);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                new UsuarioDetails(u), null,
                List.of(new SimpleGrantedAuthority("ROLE_" + rol.name())));
        return request -> {
            SecurityContextHolder.getContext().setAuthentication(auth);
            return request;
        };
    }

    @Test
    void findAll_staff_retornaTodas() throws Exception {
        when(ventaService.findAll()).thenReturn(List.of(venta(1, 5)));

        mockMvc.perform(get("/api/ventas").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.ventas.length()").value(1));

        verify(ventaService).findAll();
    }

    @Test
    void findAll_cliente_retornaSoloPropias() throws Exception {
        when(ventaService.findByClienteId(5)).thenReturn(List.of(venta(1, 5)));

        mockMvc.perform(get("/api/ventas").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.ventas.length()").value(1));

        verify(ventaService).findByClienteId(5);
    }

    @Test
    void findById_duenoPuedeVer() throws Exception {
        when(ventaService.findById(1L)).thenReturn(venta(1, 5));

        mockMvc.perform(get("/api/ventas/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1000));
    }

    @Test
    void findById_otroCliente_retorna403() throws Exception {
        when(ventaService.findById(1L)).thenReturn(venta(1, 5));

        mockMvc.perform(get("/api/ventas/1").with(asUser(Rol.CLIENTE, 99)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_staffPuedeVender() throws Exception {
        when(ventaService.save(any(Venta.class))).thenAnswer(inv -> {
            Venta v = inv.getArgument(0);
            v.setId(7);
            v.setCliente(Usuario.builder().id(5).build());
            return v;
        });

        VentaRequest request = new VentaRequest(5, null,
                List.of(new DetalleVentaRequest(1, 2, null)));
        mockMvc.perform(post("/api/ventas")
                        .with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteId").value(5));
    }

    @Test
    void create_inventario_retorna403() throws Exception {
        VentaRequest request = new VentaRequest(5, null,
                List.of(new DetalleVentaRequest(1, 2, null)));
        mockMvc.perform(post("/api/ventas")
                        .with(asUser(Rol.INVENTARIO, 31))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_cliente_retorna403() throws Exception {
        VentaRequest request = new VentaRequest(5, null,
                List.of(new DetalleVentaRequest(1, 2, null)));
        mockMvc.perform(post("/api/ventas")
                        .with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_sinDetalles_retorna400() throws Exception {
        VentaRequest request = new VentaRequest(5, null, List.of());
        mockMvc.perform(post("/api/ventas")
                        .with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findByCliente_otroCliente_retorna403() throws Exception {
        mockMvc.perform(get("/api/ventas/cliente/5").with(asUser(Rol.CLIENTE, 99)))
                .andExpect(status().isForbidden());
    }
}
