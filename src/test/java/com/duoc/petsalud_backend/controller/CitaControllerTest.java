package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.CitaCreateRequest;
import com.duoc.petsalud_backend.dto.request.CitaEstadoRequest;
import com.duoc.petsalud_backend.dto.request.CitaUpdateRequest;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.CitaService;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.RegistroService;
import com.duoc.petsalud_backend.service.VacunaService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CitaController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class CitaControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    CitaService citaService;

    @MockitoBean
    MascotaService mascotaService;

    @MockitoBean
    VacunaService vacunaService;

    @MockitoBean
    RegistroService registroService;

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

    private Cita cita(long id, EstadoCita estado) {
        return Cita.builder()
                .id(id).motivo("Control").horario(LocalDateTime.now().plusDays(1))
                .tipo_servicio(ServiceType.CONSULTA).estado(estado)
                .mascota(Mascota.builder().id(10)
                        .propietario(usuario(Rol.CLIENTE, 5)).build())
                .trabajador(Trabajador.builder().id(20).rol(Rol.VETERINARIO).build())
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
        when(citaService.findAll()).thenReturn(List.of(cita(1, EstadoCita.AGENDADA)));

        mockMvc.perform(get("/api/citas").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.citas").isArray())
                .andExpect(jsonPath("$._embedded.citas.length()").value(1));

        verify(citaService).findAll();
    }

    @Test
    void findAll_cliente_retornaSoloPropias() throws Exception {
        when(citaService.findByMascotaPropietarioId(5)).thenReturn(List.of(cita(1, EstadoCita.AGENDADA)));

        mockMvc.perform(get("/api/citas").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.citas.length()").value(1));

        verify(citaService).findByMascotaPropietarioId(5);
    }

    @Test
    void findAll_staffNoRecepcionista_retornaSoloAsignadas() throws Exception {
        when(citaService.findByTrabajadorId(20)).thenReturn(List.of(cita(1, EstadoCita.AGENDADA)));

        mockMvc.perform(get("/api/citas").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.citas.length()").value(1));

        verify(citaService).findByTrabajadorId(20);
        verify(citaService, never()).findAll();
    }

    @Test
    void findByEstado_staffEscopadoFiltraAsignadas() throws Exception {
        Cita asignada = cita(1, EstadoCita.AGENDADA);
        Cita asignadaOtra = cita(2, EstadoCita.CONFIRMADA);
        when(citaService.findByTrabajadorId(20)).thenReturn(List.of(asignada, asignadaOtra));

        mockMvc.perform(get("/api/citas/estado/AGENDADA").with(asUser(Rol.PELUQUERO, 20)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.citas.length()").value(1));

        verify(citaService).findByTrabajadorId(20);
        verify(citaService, never()).findByEstado(any());
    }

    @Test
    void findByEstado_filtraPorEstado() throws Exception {
        when(citaService.findByEstado(EstadoCita.CONFIRMADA))
                .thenReturn(List.of(cita(1, EstadoCita.CONFIRMADA)));

        mockMvc.perform(get("/api/citas/estado/CONFIRMADA").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.citas.length()").value(1));

        verify(citaService).findByEstado(EstadoCita.CONFIRMADA);
    }

    @Test
    void findByRango_pasaDesdeYHasta() throws Exception {
        when(citaService.findByHorarioBetween(any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/rango")
                        .param("desde", "2026-12-01T00:00:00")
                        .param("hasta", "2026-12-31T23:59:59")
                        .with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk());

        verify(citaService).findByHorarioBetween(any(), any());
    }

    @Test
    void findDisponibles_devuelveTrabajadores() throws Exception {
        Trabajador vet = Trabajador.builder()
                .id(20).email("vet@test.cl").rol(Rol.VETERINARIO).activo(true).build();
        when(citaService.findDisponibles(ServiceType.CONSULTA, LocalDateTime.of(2026, 12, 20, 10, 0)))
                .thenReturn(List.of(vet));

        mockMvc.perform(get("/api/citas/disponibilidad")
                        .param("tipo", "CONSULTA")
                        .param("horario", "2026-12-20T10:00:00")
                        .with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.trabajadores.length()").value(1));

        verify(citaService).findDisponibles(ServiceType.CONSULTA, LocalDateTime.of(2026, 12, 20, 10, 0));
    }

    @Test
    void findByMascotaYTrabajador_filtranPorId() throws Exception {
        when(citaService.findByMascotaId(10)).thenReturn(List.of());
        when(citaService.findByTrabajadorId(20)).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/mascota/10").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/trabajador/20").with(asUser(Rol.RECEPCIONISTA, 30)))
                .andExpect(status().isOk());

        verify(citaService).findByMascotaId(10);
        verify(citaService).findByTrabajadorId(20);
    }

    @Test
    void findByEstado_cliente_escopaAPropietario() throws Exception {
        Cita propia = cita(1, EstadoCita.AGENDADA);
        Cita otra = cita(2, EstadoCita.AGENDADA);
        when(citaService.findByMascotaPropietarioId(5)).thenReturn(List.of(propia, otra));

        mockMvc.perform(get("/api/citas/estado/AGENDADA").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.citas.length()").value(2));

        verify(citaService).findByMascotaPropietarioId(5);
        verify(citaService, never()).findByEstado(any());
    }

    @Test
    void findByMascota_clienteMascotaAjena_retorna403() throws Exception {
        when(mascotaService.findById(10)).thenReturn(
                Mascota.builder().id(10).propietario(usuario(Rol.CLIENTE, 5)).build());

        mockMvc.perform(get("/api/citas/mascota/10").with(asUser(Rol.CLIENTE, 9)))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_dueno_retorna200() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(get("/api/citas/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mascotaId").value(10))
                .andExpect(jsonPath("$.trabajadorId").value(20))
                .andExpect(jsonPath("$._links.self.href").exists());
    }

    @Test
    void get_otroCliente_retorna403() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(get("/api/citas/1").with(asUser(Rol.CLIENTE, 9)))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_trabajadorAsignadoY_gte_retorna200() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(get("/api/citas/1").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/citas/1").with(asUser(Rol.GTE_GRAL, 1)))
                .andExpect(status().isOk());
    }

    @Test
    void get_staffNoAsignado_retorna403() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(get("/api/citas/1").with(asUser(Rol.PELUQUERO, 99)))
                .andExpect(status().isForbidden());
    }

    @Test
    void put_staffActualiza_200() throws Exception {
        Cita c = cita(1, EstadoCita.AGENDADA);
        when(citaService.findById(1)).thenReturn(c);
        when(citaService.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(put("/api/citas/1").with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CitaUpdateRequest("Nuevo motivo", c.getHorario(),
                                        ServiceType.CONSULTA, 10, 20))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.motivo").value("Nuevo motivo"));
    }

    @Test
    void put_duenoNoPuede_retorna403() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(put("/api/citas/1").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CitaUpdateRequest("x", LocalDateTime.now().plusDays(1),
                                        ServiceType.CONSULTA, 10, 20))))
                .andExpect(status().isForbidden());
    }

    @Test
    void patch_staffCambiaEstado_200() throws Exception {
        Cita c = cita(1, EstadoCita.AGENDADA);
        when(citaService.findById(1)).thenReturn(c);
        when(citaService.cambiarEstado(eq(1L), eq(EstadoCita.CONFIRMADA)))
                .thenReturn(cita(1, EstadoCita.CONFIRMADA));

        mockMvc.perform(patch("/api/citas/1/estado").with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CitaEstadoRequest(EstadoCita.CONFIRMADA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMADA"));
    }

    @Test
    void patch_duenoSoloPuedeCancelar() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));
        when(citaService.cambiarEstado(eq(1L), eq(EstadoCita.CANCELADA)))
                .thenReturn(cita(1, EstadoCita.CANCELADA));

        mockMvc.perform(patch("/api/citas/1/estado").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CitaEstadoRequest(EstadoCita.CANCELADA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADA"));

        mockMvc.perform(patch("/api/citas/1/estado").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CitaEstadoRequest(EstadoCita.CONFIRMADA))))
                .andExpect(status().isForbidden());
    }

    @Test
    void patch_sinEstado_retorna400() throws Exception {
        mockMvc.perform(patch("/api/citas/1/estado").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void delete_duenoCancela_204() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));
        when(citaService.cancelar(1)).thenReturn(cita(1, EstadoCita.CANCELADA));

        mockMvc.perform(delete("/api/citas/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isNoContent());

        verify(citaService).cancelar(1);
    }

    @Test
    void delete_otroCliente_retorna403() throws Exception {
        when(citaService.findById(1)).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(delete("/api/citas/1").with(asUser(Rol.CLIENTE, 9)))
                .andExpect(status().isForbidden());
    }

    private CitaCreateRequest createRequest() {
        return new CitaCreateRequest("Control", LocalDateTime.now().plusDays(1),
                ServiceType.CONSULTA, 10, 20);
    }

    @Test
    void create_staff_retorna201() throws Exception {
        Cita saved = cita(1, EstadoCita.AGENDADA);
        when(citaService.save(any(Cita.class))).thenReturn(saved);

        mockMvc.perform(post("/api/citas").with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("AGENDADA"));
    }

    @Test
    void create_inventario_retorna403() throws Exception {
        mockMvc.perform(post("/api/citas").with(asUser(Rol.INVENTARIO, 40))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_clientePropiaMascota_retorna201() throws Exception {
        when(mascotaService.findById(10)).thenReturn(
                Mascota.builder().id(10).propietario(usuario(Rol.CLIENTE, 5)).build());
        when(citaService.save(any(Cita.class))).thenReturn(cita(1, EstadoCita.AGENDADA));

        mockMvc.perform(post("/api/citas").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isCreated());
    }

    @Test
    void create_clienteMascotaAjena_retorna403() throws Exception {
        when(mascotaService.findById(10)).thenReturn(
                Mascota.builder().id(10).propietario(usuario(Rol.CLIENTE, 5)).build());

        mockMvc.perform(post("/api/citas").with(asUser(Rol.CLIENTE, 9))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_sinHorario_retorna400() throws Exception {
        mockMvc.perform(post("/api/citas").with(asUser(Rol.CLIENTE, 5))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CitaCreateRequest("x", null, ServiceType.CONSULTA, 10, 20))))
                .andExpect(status().isBadRequest());
    }
}
