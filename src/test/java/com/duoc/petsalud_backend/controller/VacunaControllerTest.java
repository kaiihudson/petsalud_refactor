package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.VacunaRequest;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Vacuna;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.VacunaService;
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
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VacunaController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class VacunaControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    VacunaService vacunaService;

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

    private Vacuna vacuna(long id, long mascotaId, long propietarioId) {
        return Vacuna.builder().id(id).nombre("Antirrábica")
                .fechaAplicacion(LocalDate.of(2026, 1, 10))
                .proximaDosis(LocalDate.of(2027, 1, 10))
                .cita(Cita.builder().id(50).build())
                .mascota(Mascota.builder().id(mascotaId)
                        .propietario(usuario(Rol.CLIENTE, propietarioId)).build())
                .build();
    }

    @Test
    void findAll_veterinario_veTodas() throws Exception {
        when(vacunaService.findAll()).thenReturn(List.of(vacuna(1, 10, 5)));

        mockMvc.perform(get("/api/vacunas").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.vacunas.length()").value(1));

        verify(vacunaService).findAll();
    }

    @Test
    void findAll_cliente_veSoloPropias() throws Exception {
        when(vacunaService.findByMascotaPropietarioId(5)).thenReturn(List.of(vacuna(1, 10, 5)));

        mockMvc.perform(get("/api/vacunas").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk());

        verify(vacunaService).findByMascotaPropietarioId(5);
    }

    @Test
    void findAll_recepcionista_403() throws Exception {
        mockMvc.perform(get("/api/vacunas").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isForbidden());
    }

    @Test
    void findByMascota_clienteAjena_403() throws Exception {
        when(mascotaService.findById(10)).thenReturn(
                Mascota.builder().id(10).propietario(usuario(Rol.CLIENTE, 99)).build());

        mockMvc.perform(get("/api/vacunas/mascota/10").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void findById_dueno_200() throws Exception {
        when(vacunaService.findById(1)).thenReturn(vacuna(1, 10, 5));

        mockMvc.perform(get("/api/vacunas/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Antirrábica"));
    }

    @Test
    void create_veterinario_201() throws Exception {
        VacunaRequest request = new VacunaRequest(50, "Antirrábica",
                LocalDate.of(2026, 1, 10), LocalDate.of(2027, 1, 10));
        when(vacunaService.save(any(Vacuna.class))).thenReturn(vacuna(1, 10, 5));

        mockMvc.perform(post("/api/vacunas").with(asUser(Rol.VETERINARIO, 20))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void create_cliente_403() throws Exception {
        VacunaRequest request = new VacunaRequest(50, "Antirrábica", null, null);

        mockMvc.perform(post("/api/vacunas").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_vetTecnico_200() throws Exception {
        VacunaRequest request = new VacunaRequest(50, "Antirrábica",
                LocalDate.of(2026, 1, 10), LocalDate.of(2027, 6, 1));
        when(vacunaService.findById(1)).thenReturn(vacuna(1, 10, 5));
        when(vacunaService.save(any(Vacuna.class))).thenReturn(vacuna(1, 10, 5));

        mockMvc.perform(put("/api/vacunas/1").with(asUser(Rol.VET_TECNICO, 21))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(vacunaService).save(any(Vacuna.class));
    }
}
