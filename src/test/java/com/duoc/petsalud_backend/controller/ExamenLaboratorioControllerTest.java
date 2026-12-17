package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.ExamenLaboratorioRequest;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.ExamenLaboratorio;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.ExamenLaboratorioService;
import com.duoc.petsalud_backend.service.MascotaService;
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

@WebMvcTest(ExamenLaboratorioController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class ExamenLaboratorioControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    ExamenLaboratorioService examenService;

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

    private ExamenLaboratorio examen(long id, long mascotaId, long propietarioId) {
        return ExamenLaboratorio.builder().id(id).tipo("Hemograma")
                .resultado("Normal")
                .fecha(LocalDate.of(2026, 1, 10))
                .cita(Cita.builder().id(50).build())
                .mascota(Mascota.builder().id(mascotaId)
                        .propietario(usuario(Rol.CLIENTE, propietarioId)).build())
                .build();
    }

    @Test
    void findAll_veterinario_veTodos() throws Exception {
        when(examenService.findAll()).thenReturn(List.of(examen(1, 10, 5)));

        mockMvc.perform(get("/api/examenes").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.examenes.length()").value(1));

        verify(examenService).findAll();
    }

    @Test
    void findAll_cliente_veSoloPropios() throws Exception {
        when(examenService.findByMascotaPropietarioId(5))
                .thenReturn(List.of(examen(1, 10, 5)));

        mockMvc.perform(get("/api/examenes").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk());

        verify(examenService).findByMascotaPropietarioId(5);
    }

    @Test
    void findAll_recepcionista_403() throws Exception {
        mockMvc.perform(get("/api/examenes").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isForbidden());
    }

    @Test
    void findByMascota_clienteAjena_403() throws Exception {
        when(mascotaService.findById(10)).thenReturn(
                Mascota.builder().id(10).propietario(usuario(Rol.CLIENTE, 99)).build());

        mockMvc.perform(get("/api/examenes/mascota/10").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isForbidden());
    }

    @Test
    void findById_dueno_200() throws Exception {
        when(examenService.findById(1)).thenReturn(examen(1, 10, 5));

        mockMvc.perform(get("/api/examenes/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Hemograma"));
    }

    @Test
    void create_veterinario_201() throws Exception {
        ExamenLaboratorioRequest request = new ExamenLaboratorioRequest(50, "Hemograma",
                "Normal", LocalDate.of(2026, 1, 10));
        when(examenService.save(any(ExamenLaboratorio.class))).thenReturn(examen(1, 10, 5));

        mockMvc.perform(post("/api/examenes").with(asUser(Rol.VETERINARIO, 20))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void create_cliente_403() throws Exception {
        ExamenLaboratorioRequest request = new ExamenLaboratorioRequest(50, "X", null, null);

        mockMvc.perform(post("/api/examenes").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_vetTecnico_200() throws Exception {
        ExamenLaboratorioRequest request = new ExamenLaboratorioRequest(50, "Hemograma",
                "Alterado", LocalDate.of(2026, 1, 12));
        when(examenService.findById(1)).thenReturn(examen(1, 10, 5));
        when(examenService.save(any(ExamenLaboratorio.class))).thenReturn(examen(1, 10, 5));

        mockMvc.perform(put("/api/examenes/1").with(asUser(Rol.VET_TECNICO, 21))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        verify(examenService).save(any(ExamenLaboratorio.class));
    }
}
