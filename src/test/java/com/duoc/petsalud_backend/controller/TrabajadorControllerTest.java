package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.TrabajadorCreateRequest;
import com.duoc.petsalud_backend.dto.request.TrabajadorUpdateRequest;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.TrabajadorService;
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

import java.time.LocalTime;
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

@WebMvcTest(TrabajadorController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class TrabajadorControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    TrabajadorService trabajadorService;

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

    private Trabajador trabajador(Rol rol, long id) {
        return Trabajador.builder()
                .id(id).email("trab" + id + "@test.cl").password("hash")
                .nombre("Nombre").apellido("Apellido").rol(rol).activo(true)
                .inicioTurno(LocalTime.of(9, 0)).finTurno(LocalTime.of(18, 0))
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

    private String createBody(Rol rol) throws Exception {
        return objectMapper.writeValueAsString(new TrabajadorCreateRequest(
                "vet@test.cl", rol, "clave", "Ana", "Pérez", null, null,
                LocalTime.of(9, 0), LocalTime.of(18, 0)));
    }

    @Test
    void create_gteSucursalCreaVeterinario_retorna201() throws Exception {
        when(usuarioService.findByEmail("vet@test.cl")).thenReturn(Optional.empty());
        when(trabajadorService.save(any(Trabajador.class))).thenAnswer(inv -> {
            Trabajador t = inv.getArgument(0);
            t.setId(10);
            return t;
        });

        mockMvc.perform(post("/api/trabajadores").with(asUser(Rol.GTE_SUCURSAL, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.VETERINARIO)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("VETERINARIO"))
                .andExpect(jsonPath("$.inicioTurno").value("09:00:00"))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void create_rolNoStaff_retorna400() throws Exception {
        mockMvc.perform(post("/api/trabajadores").with(asUser(Rol.ADMINISTRADOR, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.CLIENTE)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_rolAdminNoEsStaff_retorna400() throws Exception {
        mockMvc.perform(post("/api/trabajadores").with(asUser(Rol.GTE_GRAL, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.ADMINISTRADOR)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_selfEdit_noPermiteCambiarTurno() throws Exception {
        Trabajador target = trabajador(Rol.VETERINARIO, 5);
        when(trabajadorService.findById(5)).thenReturn(target);
        when(trabajadorService.save(any(Trabajador.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/trabajadores/5").with(asUser(Rol.VETERINARIO, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TrabajadorUpdateRequest(
                                null, "Nuevo", "Apellido", null, null,
                                LocalTime.of(22, 0), LocalTime.of(23, 0)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nuevo"))
                .andExpect(jsonPath("$.inicioTurno").value("09:00:00"));
    }

    @Test
    void update_otroSinPermiso_retorna403() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));

        mockMvc.perform(put("/api/trabajadores/5").with(asUser(Rol.VETERINARIO, 9))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new TrabajadorUpdateRequest(null, "X", "Y", null, null, null, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_gteSucursalEditaTrabajador_retorna200() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));
        when(trabajadorService.save(any(Trabajador.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/trabajadores/5").with(asUser(Rol.GTE_SUCURSAL, 1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new TrabajadorUpdateRequest(
                                null, "Editado", "Apellido", null, null,
                                LocalTime.of(10, 0), LocalTime.of(19, 0)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicioTurno").value("10:00:00"));
    }

    @Test
    void get_self_retorna200() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));

        mockMvc.perform(get("/api/trabajadores/5").with(asUser(Rol.VETERINARIO, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("VETERINARIO"))
                .andExpect(jsonPath("$.inicioTurno").value("09:00:00"))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void get_otroSinPermiso_retorna403() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));

        mockMvc.perform(get("/api/trabajadores/5").with(asUser(Rol.VETERINARIO, 9)))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_gteSucursalVeTrabajador_retorna200() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));

        mockMvc.perform(get("/api/trabajadores/5").with(asUser(Rol.GTE_SUCURSAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("VETERINARIO"));
    }

    @Test
    void findAll_gteGral_retorna200yCliente_403() throws Exception {
        when(trabajadorService.findAll()).thenReturn(List.of(trabajador(Rol.VETERINARIO, 5)));

        mockMvc.perform(get("/api/trabajadores").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.trabajadores").isArray())
                .andExpect(jsonPath("$._embedded.trabajadores.length()").value(1));

        assertThatThrownBy(() -> mockMvc.perform(get("/api/trabajadores").with(asUser(Rol.CLIENTE, 5))))
                .hasCauseInstanceOf(AuthorizationDeniedException.class);
    }

    @Test
    void delete_gteGralDesactivaTrabajador_204() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));

        mockMvc.perform(delete("/api/trabajadores/5").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isNoContent());

        verify(trabajadorService).deleteById(5);
    }

    @Test
    void delete_clienteNoPuede_retorna403() throws Exception {
        when(trabajadorService.findById(5)).thenReturn(trabajador(Rol.VETERINARIO, 5));

        assertThatThrownBy(() -> mockMvc.perform(delete("/api/trabajadores/5").with(asUser(Rol.CLIENTE, 9))))
                .hasCauseInstanceOf(AuthorizationDeniedException.class);
    }
}
