package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.JwtUtils;
import com.duoc.petsalud_backend.security.UsuarioDetails;
import com.duoc.petsalud_backend.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AuthenticationManager authenticationManager;

    @MockitoBean
    JwtUtils jwtUtils;

    @MockitoBean
    UsuarioService usuarioService;

    private Usuario usuario() {
        return Usuario.builder()
                .id(1).email("cliente@test.cl").password("hash")
                .nombre("Ana").apellido("Pérez").rol(Rol.CLIENTE).activo(true)
                .build();
    }

    @Test
    void login_credencialesValidas_retornaTokenYUsuario() throws Exception {
        Usuario usuario = usuario();
        Authentication auth = new UsernamePasswordAuthenticationToken(
                new UsuarioDetails(usuario), null, null);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(auth);
        when(jwtUtils.generateToken("cliente@test.cl")).thenReturn("jwt-token");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente@test.cl\",\"password\":\"clave\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.usuario.email").value("cliente@test.cl"))
                .andExpect(jsonPath("$.usuario.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.usuario.password").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void login_credencialesInvalidas_retorna401() throws Exception {
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("bad"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.cl\",\"password\":\"mal\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_camposVacios_retorna400() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_datosValidos_retorna201ConRolCliente() throws Exception {
        when(usuarioService.findByEmail("nuevo@test.cl")).thenReturn(Optional.empty());
        Usuario saved = usuario();
        saved.setId(2);
        saved.setEmail("nuevo@test.cl");
        when(usuarioService.save(any(Usuario.class))).thenReturn(saved);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"nuevo@test.cl\",\"password\":\"clave\","
                                + "\"nombre\":\"Ana\",\"apellido\":\"Pérez\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("nuevo@test.cl"))
                .andExpect(jsonPath("$.rol").value("CLIENTE"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$._links.self.href").exists());

        verify(usuarioService).save(org.mockito.ArgumentMatchers.argThat(
                u -> u.getRol() == Rol.CLIENTE && "nuevo@test.cl".equals(u.getEmail())));
    }

    @Test
    void register_emailDuplicado_retorna409() throws Exception {
        when(usuarioService.findByEmail("cliente@test.cl")).thenReturn(Optional.of(usuario()));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"cliente@test.cl\",\"password\":\"clave\","
                                + "\"nombre\":\"Ana\",\"apellido\":\"Pérez\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void register_camposVacios_retorna400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\",\"password\":\"\",\"nombre\":\"\",\"apellido\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
