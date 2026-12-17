package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.SucursalRequest;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.JwtUtils;
import com.duoc.petsalud_backend.security.SecurityConfig;
import com.duoc.petsalud_backend.security.UsuarioDetailService;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.SucursalService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SucursalController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(SecurityConfig.class)
class SucursalControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    SucursalService sucursalService;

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
    void findAll_cualquierAutenticado() throws Exception {
        when(sucursalService.findAll()).thenReturn(List.of(
                Sucursal.builder().id(1).direccion("Calle 1").build()));

        mockMvc.perform(get("/api/sucursales").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.sucursales.length()").value(1));
    }

    @Test
    void create_gteSucursal_retorna403() throws Exception {
        SucursalRequest request = new SucursalRequest("Av. Norte 1");
        mockMvc.perform(post("/api/sucursales")
                        .with(asUser(Rol.GTE_SUCURSAL, 40))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_gteGral_retorna201() throws Exception {
        when(sucursalService.save(any(Sucursal.class))).thenAnswer(inv -> {
            Sucursal s = inv.getArgument(0);
            s.setId(7);
            return s;
        });

        SucursalRequest request = new SucursalRequest("Av. Norte 1");
        mockMvc.perform(post("/api/sucursales")
                        .with(asUser(Rol.GTE_GRAL, 41))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.direccion").value("Av. Norte 1"));
    }

    @Test
    void delete_admin_elimina() throws Exception {
        mockMvc.perform(delete("/api/sucursales/1").with(asUser(Rol.ADMINISTRADOR, 50)))
                .andExpect(status().isNoContent());

        verify(sucursalService).deleteById(1);
    }
}
