package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.entity.Notificacion;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.NotificacionService;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificacionController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class NotificacionControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    NotificacionService notificacionService;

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

    private Notificacion notificacion(long id, boolean leida) {
        return Notificacion.builder()
                .id(id).tipo(TipoNotificacion.CITA_AGENDADA).mensaje("Cita agendada")
                .leida(leida).createdAt(LocalDateTime.now())
                .usuario(Usuario.builder().id(5).build())
                .build();
    }

    @Test
    void findAll_retornaNotificacionesDelUsuario() throws Exception {
        when(notificacionService.findByUsuarioId(eq(5L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(notificacion(1, false))));

        mockMvc.perform(get("/api/notificaciones").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded").exists());

        verify(notificacionService).findByUsuarioId(eq(5L), any(Pageable.class));
    }

    @Test
    void findAll_aceptaPageYSize() throws Exception {
        when(notificacionService.findByUsuarioId(eq(5L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        mockMvc.perform(get("/api/notificaciones").param("page", "2").param("size", "5")
                        .with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(5))
                .andExpect(jsonPath("$.page.number").value(2));
    }

    @Test
    void marcarTodasLeidas_retorna204() throws Exception {
        mockMvc.perform(patch("/api/notificaciones/leidas").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isNoContent());

        verify(notificacionService).marcarTodasLeidas(5);
    }

    @Test
    void marcarLeida_retorna200() throws Exception {
        when(notificacionService.marcarLeida(1, 5)).thenReturn(notificacion(1, true));

        mockMvc.perform(patch("/api/notificaciones/1/leida").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leida").value(true));

        verify(notificacionService).marcarLeida(1, 5);
    }

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @Test
    void enviarMasiva_recepcionista_200() throws Exception {
        when(notificacionService.notificarMasiva("Promo")).thenReturn(3);

        mockMvc.perform(post("/api/notificaciones/masiva").with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new com.duoc.petsalud_backend.dto.request.NotificacionMasivaRequest("Promo"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enviados").value(3));
    }

    @Test
    void enviarMasiva_cliente_403() throws Exception {
        mockMvc.perform(post("/api/notificaciones/masiva").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new com.duoc.petsalud_backend.dto.request.NotificacionMasivaRequest("Promo"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void enviarMasiva_mensajeVacio_400() throws Exception {
        mockMvc.perform(post("/api/notificaciones/masiva").with(asUser(Rol.GTE_GRAL, 40))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new com.duoc.petsalud_backend.dto.request.NotificacionMasivaRequest("  "))))
                .andExpect(status().isBadRequest());
    }
}
