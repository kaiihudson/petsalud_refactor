package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.GerenteCreateRequest;
import com.duoc.petsalud_backend.dto.request.GerenteUpdateRequest;
import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.GerenteService;
import com.duoc.petsalud_backend.service.UsuarioService;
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
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GerenteController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class GerenteControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    GerenteService gerenteService;

    @MockitoBean
    UsuarioService usuarioService;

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

    private Gerente gerente(long id, long sucursalId) {
        return Gerente.builder()
                .id(id).email("ger" + id + "@test.cl").password("hash")
                .nombre("Nombre").apellido("Apellido").rol(Rol.GTE_SUCURSAL).activo(true)
                .sucursal(Sucursal.builder().id(sucursalId).build())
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

    private String createBody() throws Exception {
        return objectMapper.writeValueAsString(new GerenteCreateRequest(
                "gerente@test.cl", "clave", "Ana", "Pérez", null, null, 7));
    }

    @Test
    void create_adminCreaGerente_retorna201() throws Exception {
        when(usuarioService.findByEmail("gerente@test.cl")).thenReturn(Optional.empty());
        when(gerenteService.save(any(Gerente.class))).thenAnswer(inv -> {
            Gerente g = inv.getArgument(0);
            g.setId(10);
            return g;
        });

        mockMvc.perform(post("/api/gerentes").with(asUser(Rol.ADMINISTRADOR, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("GTE_SUCURSAL"))
                .andExpect(jsonPath("$.sucursalId").value(7))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void create_gteGralCreaGerente_retorna201() throws Exception {
        when(usuarioService.findByEmail("gerente@test.cl")).thenReturn(Optional.empty());
        when(gerenteService.save(any(Gerente.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/gerentes").with(asUser(Rol.GTE_GRAL, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void create_emailDuplicado_retorna409() throws Exception {
        when(usuarioService.findByEmail("gerente@test.cl")).thenReturn(Optional.of(usuario(Rol.CLIENTE, 5)));

        mockMvc.perform(post("/api/gerentes").with(asUser(Rol.ADMINISTRADOR, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody()))
                .andExpect(status().isConflict());
    }

    @Test
    void update_selfEdit_noPermiteCambiarSucursal() throws Exception {
        Gerente target = gerente(5, 7);
        when(gerenteService.findById(5)).thenReturn(target);
        when(gerenteService.save(any(Gerente.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/gerentes/5").with(asUser(Rol.GTE_SUCURSAL, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new GerenteUpdateRequest(null, "Nuevo", "Apellido", null, null, 99L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nuevo"))
                .andExpect(jsonPath("$.sucursalId").value(7));
    }

    @Test
    void update_gteGralPuedeCambiarSucursal_retorna200() throws Exception {
        Gerente target = gerente(5, 7);
        when(gerenteService.findById(5)).thenReturn(target);
        when(gerenteService.save(any(Gerente.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/gerentes/5").with(asUser(Rol.GTE_GRAL, 1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new GerenteUpdateRequest(null, "Editado", "Apellido", null, null, 99L))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sucursalId").value(99));
    }

    @Test
    void update_otroSinPermiso_retorna403() throws Exception {
        when(gerenteService.findById(5)).thenReturn(gerente(5, 7));

        mockMvc.perform(put("/api/gerentes/5").with(asUser(Rol.GTE_SUCURSAL, 9))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new GerenteUpdateRequest(null, "X", "Y", null, null, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_self_retorna200() throws Exception {
        when(gerenteService.findById(5)).thenReturn(gerente(5, 7));

        mockMvc.perform(get("/api/gerentes/5").with(asUser(Rol.GTE_SUCURSAL, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("GTE_SUCURSAL"))
                .andExpect(jsonPath("$.sucursalId").value(7))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void get_otroSinPermiso_retorna403() throws Exception {
        when(gerenteService.findById(5)).thenReturn(gerente(5, 7));

        mockMvc.perform(get("/api/gerentes/5").with(asUser(Rol.GTE_SUCURSAL, 9)))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_gteGralVeGerente_retorna200() throws Exception {
        when(gerenteService.findById(5)).thenReturn(gerente(5, 7));

        mockMvc.perform(get("/api/gerentes/5").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sucursalId").value(7));
    }

    @Test
    void findAll_gteGral_retorna200yGteSucursal_403() throws Exception {
        when(gerenteService.findAll()).thenReturn(List.of(gerente(5, 7)));

        mockMvc.perform(get("/api/gerentes").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.gerentes").isArray())
                .andExpect(jsonPath("$._embedded.gerentes.length()").value(1));

        assertThatThrownBy(() -> mockMvc.perform(get("/api/gerentes").with(asUser(Rol.GTE_SUCURSAL, 5))))
                .hasCauseInstanceOf(AuthorizationDeniedException.class);
    }

    @Test
    void delete_gteGralDesactivaGerente_204() throws Exception {
        when(gerenteService.findById(5)).thenReturn(gerente(5, 7));

        mockMvc.perform(delete("/api/gerentes/5").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isNoContent());

        verify(gerenteService).deleteById(5);
    }

    @Test
    void delete_gteSucursalNoPuede_retorna403() throws Exception {
        when(gerenteService.findById(5)).thenReturn(gerente(5, 7));

        assertThatThrownBy(() -> mockMvc.perform(delete("/api/gerentes/5").with(asUser(Rol.GTE_SUCURSAL, 9))))
                .hasCauseInstanceOf(AuthorizationDeniedException.class);
    }
}
