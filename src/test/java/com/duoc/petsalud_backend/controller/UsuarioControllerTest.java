package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.UsuarioCreateRequest;
import com.duoc.petsalud_backend.dto.request.UsuarioUpdateRequest;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.AuditoriaService;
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
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UsuarioController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class UsuarioControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    UsuarioService usuarioService;

    @MockitoBean
    JwtUtils jwtUtils;

    @MockitoBean
    UsuarioDetailService userDetailsService;

    @MockitoBean
    AuditoriaService auditoriaService;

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

    private String createBody(Rol rol) throws Exception {
        return objectMapper.writeValueAsString(new UsuarioCreateRequest(
                "nuevo@test.cl", rol, "clave", "Ana", "Pérez", null, null));
    }

    @Test
    void create_adminCreaCliente_retorna201() throws Exception {
        when(usuarioService.findByEmail("nuevo@test.cl")).thenReturn(Optional.empty());
        when(usuarioService.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            u.setId(10);
            return u;
        });

        mockMvc.perform(post("/api/usuarios").with(asUser(Rol.ADMINISTRADOR, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.CLIENTE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void create_gteGralNoPuedeCrearAdmin_retorna403() throws Exception {
        mockMvc.perform(post("/api/usuarios").with(asUser(Rol.GTE_GRAL, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.ADMINISTRADOR)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_gteSucursalCreaCliente_201yGteGral_403() throws Exception {
        when(usuarioService.findByEmail("nuevo@test.cl")).thenReturn(Optional.empty());
        when(usuarioService.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(post("/api/usuarios").with(asUser(Rol.GTE_SUCURSAL, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.CLIENTE)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/usuarios").with(asUser(Rol.GTE_SUCURSAL, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.GTE_GRAL)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_rolInvalidoParaBase_retorna400() throws Exception {
        mockMvc.perform(post("/api/usuarios").with(asUser(Rol.ADMINISTRADOR, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.VETERINARIO)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_emailDuplicado_retorna409() throws Exception {
        when(usuarioService.findByEmail("nuevo@test.cl")).thenReturn(Optional.of(usuario(Rol.CLIENTE, 5)));

        mockMvc.perform(post("/api/usuarios").with(asUser(Rol.ADMINISTRADOR, 1))
                        .contentType(MediaType.APPLICATION_JSON).content(createBody(Rol.CLIENTE)))
                .andExpect(status().isConflict());
    }

    @Test
    void update_selfEdit_permiteEditarPropioPerfil() throws Exception {
        Usuario target = usuario(Rol.CLIENTE, 5);
        when(usuarioService.findById(5)).thenReturn(target);
        when(usuarioService.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/usuarios/5").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UsuarioUpdateRequest("", "Nuevo", "Apellido", "123", "Calle 1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nuevo"));

        verify(usuarioService).save(argThat(u -> u.getRol() == Rol.CLIENTE
                && "cliente5@test.cl".equals(u.getEmail())));
    }

    @Test
    void update_otroUsuarioSinPermiso_retorna403() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));

        mockMvc.perform(put("/api/usuarios/5").with(asUser(Rol.CLIENTE, 9))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UsuarioUpdateRequest(null, "X", "Y", null, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_gteGralEditaCliente_retorna200() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));
        when(usuarioService.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/usuarios/5").with(asUser(Rol.GTE_GRAL, 1))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UsuarioUpdateRequest(null, "Editado", "Apellido", null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Editado"));
    }

    @Test
    void get_self_retorna200() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));

        mockMvc.perform(get("/api/usuarios/5").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente5@test.cl"))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void get_otroSinPermiso_retorna403() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));

        mockMvc.perform(get("/api/usuarios/5").with(asUser(Rol.CLIENTE, 9)))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_gteGralVeCliente_retorna200() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));

        mockMvc.perform(get("/api/usuarios/5").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rol").value("CLIENTE"));
    }

    @Test
    void findAll_gteSucursal_retorna200yCliente_403() throws Exception {
        when(usuarioService.findAll()).thenReturn(List.of(
                usuario(Rol.CLIENTE, 5), usuario(Rol.ADMINISTRADOR, 1)));

        mockMvc.perform(get("/api/usuarios").with(asUser(Rol.GTE_SUCURSAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.usuarios").isArray())
                .andExpect(jsonPath("$._embedded.usuarios.length()").value(2));

        assertThatThrownBy(() -> mockMvc.perform(get("/api/usuarios").with(asUser(Rol.CLIENTE, 5))))
                .hasCauseInstanceOf(AuthorizationDeniedException.class);
    }

    @Test
    void delete_gteGralDesactivaCliente_204() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));

        mockMvc.perform(delete("/api/usuarios/5").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isNoContent());

        verify(usuarioService).deleteById(5);
    }

    @Test
    void anonimizar_adminAnonimizaCliente_204() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.CLIENTE, 5));

        mockMvc.perform(post("/api/usuarios/5/anonimizar").with(asUser(Rol.ADMINISTRADOR, 1)))
                .andExpect(status().isNoContent());

        verify(usuarioService).anonimizar(5);
    }

    @Test
    void anonimizar_self_retorna400() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.ADMINISTRADOR, 5));

        mockMvc.perform(post("/api/usuarios/5/anonimizar").with(asUser(Rol.ADMINISTRADOR, 5)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void delete_gteGralNoPuedeBorrarAdmin_retorna403() throws Exception {
        when(usuarioService.findById(5)).thenReturn(usuario(Rol.ADMINISTRADOR, 5));

        mockMvc.perform(delete("/api/usuarios/5").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isForbidden());
    }
}
