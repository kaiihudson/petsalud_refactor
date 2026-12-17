package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.MascotaRequest;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.MascotaService;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MascotaController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class MascotaControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    MascotaService mascotaService;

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

    private Mascota mascota(long id, long propietarioId) {
        return Mascota.builder()
                .id(id).nombre("Firulais").especie("Perro").raza("Labrador")
                .sexo("Macho").observaciones("Buena onda")
                .propietario(usuario(Rol.CLIENTE, propietarioId))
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

    private String body() throws Exception {
        return objectMapper.writeValueAsString(
                new MascotaRequest("Firulais", "Perro", "Labrador", "Macho", "Buena onda"));
    }

    @Test
    void create_clienteCreaParaSiMismo_201() throws Exception {
        when(mascotaService.save(any(Mascota.class))).thenAnswer(inv -> {
            Mascota m = inv.getArgument(0);
            m.setId(10);
            return m;
        });

        mockMvc.perform(post("/api/mascotas").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON).content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Firulais"))
                .andExpect(jsonPath("$.propietarioId").value(5))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void create_sinNombre_retorna400() throws Exception {
        mockMvc.perform(post("/api/mascotas").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MascotaRequest("", "Perro", null, null, null))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void findAll_cliente_retornaSoloPropias() throws Exception {
        when(mascotaService.findByPropietarioId(5)).thenReturn(List.of(mascota(1, 5)));

        mockMvc.perform(get("/api/mascotas").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.mascotas").isArray())
                .andExpect(jsonPath("$._embedded.mascotas.length()").value(1));

        verify(mascotaService).findByPropietarioId(5);
    }

    @Test
    void findAll_gte_retornaTodas() throws Exception {
        when(mascotaService.findAll()).thenReturn(List.of(mascota(1, 5), mascota(2, 9)));

        mockMvc.perform(get("/api/mascotas").with(asUser(Rol.GTE_SUCURSAL, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.mascotas.length()").value(2));

        verify(mascotaService).findAll();
    }

    @Test
    void findAll_staffMascotas_retornaTodas() throws Exception {
        when(mascotaService.findAll()).thenReturn(List.of(mascota(1, 5), mascota(2, 9)));

        mockMvc.perform(get("/api/mascotas").with(asUser(Rol.PELUQUERO, 7)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.mascotas.length()").value(2));

        verify(mascotaService).findAll();
    }

    @Test
    void get_propietario_retorna200() throws Exception {
        when(mascotaService.findById(1)).thenReturn(mascota(1, 5));

        mockMvc.perform(get("/api/mascotas/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Firulais"))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void get_otroCliente_retorna403() throws Exception {
        when(mascotaService.findById(1)).thenReturn(mascota(1, 5));

        mockMvc.perform(get("/api/mascotas/1").with(asUser(Rol.CLIENTE, 9)))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_veterinarioY_gte_retorna200() throws Exception {
        when(mascotaService.findById(1)).thenReturn(mascota(1, 5));

        mockMvc.perform(get("/api/mascotas/1").with(asUser(Rol.VETERINARIO, 7)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/mascotas/1").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk());
    }

    @Test
    void put_propietarioActualiza_200() throws Exception {
        when(mascotaService.findById(1)).thenReturn(mascota(1, 5));
        when(mascotaService.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/mascotas/1").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new MascotaRequest("Rocky", "Gato", null, "Macho", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Rocky"));
    }

    @Test
    void put_veterinarioActualiza_200() throws Exception {
        when(mascotaService.findById(1)).thenReturn(mascota(1, 5));
        when(mascotaService.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/mascotas/1").with(asUser(Rol.VETERINARIO, 7))
                        .contentType(MediaType.APPLICATION_JSON).content(body()))
                .andExpect(status().isOk());
    }

    @Test
    void put_otroCliente_retorna403() throws Exception {
        when(mascotaService.findById(1)).thenReturn(mascota(1, 5));

        mockMvc.perform(put("/api/mascotas/1").with(asUser(Rol.CLIENTE, 9))
                        .contentType(MediaType.APPLICATION_JSON).content(body()))
                .andExpect(status().isForbidden());
    }

    @Test
    void delete_admin_204() throws Exception {
        mockMvc.perform(delete("/api/mascotas/1").with(asUser(Rol.ADMINISTRADOR, 1)))
                .andExpect(status().isNoContent());

        verify(mascotaService).deleteById(1);
    }

    @Test
    void delete_gteNoPuede() throws Exception {
        assertThatThrownBy(() -> mockMvc.perform(
                delete("/api/mascotas/1").with(asUser(Rol.GTE_GRAL, 1))))
                .hasCauseInstanceOf(AuthorizationDeniedException.class);
    }
}
