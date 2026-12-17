package com.duoc.petsalud_backend.controller;

import com.duoc.petsalud_backend.dto.request.RegistroRequest;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Mascota;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.Trabajador;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.security.*;
import com.duoc.petsalud_backend.service.CitaService;
import com.duoc.petsalud_backend.service.MascotaService;
import com.duoc.petsalud_backend.service.RegistroService;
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
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RegistroController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({RolHierarchy.class, SecurityConfig.class})
class RegistroControllerTest {

    @Autowired
    MockMvc mockMvc;

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @MockitoBean
    RegistroService registroService;

    @MockitoBean
    CitaService citaService;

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

    private Cita cita(long id, EstadoCita estado) {
        return Cita.builder()
                .id(id).estado(estado).tipo_servicio(ServiceType.CONSULTA)
                .horario(LocalDateTime.now().plusDays(1))
                .mascota(Mascota.builder().id(10)
                        .propietario(usuario(Rol.CLIENTE, 5)).build())
                .trabajador(Trabajador.builder().id(20).rol(Rol.VETERINARIO).build())
                .build();
    }

    private Registro registro(long id) {
        Cita c = cita(1, EstadoCita.CONFIRMADA);
        return Registro.builder()
                .id(id).diagnostico("Gripe").prognosis("Reposo")
                .cita(c).mascota(c.getMascota()).trabajador(c.getTrabajador())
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
    void findAll_veterinario_retornaSoloSuyos() throws Exception {
        when(registroService.findByTrabajadorId(20)).thenReturn(List.of(registro(1)));

        mockMvc.perform(get("/api/registros").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.registros.length()").value(1));

        verify(registroService).findByTrabajadorId(20);
    }

    @Test
    void findAll_gte_retorna403() throws Exception {
        mockMvc.perform(get("/api/registros").with(asUser(Rol.GTE_GRAL, 41)))
                .andExpect(status().isForbidden());
    }

    @Test
    void findAll_cliente_retornaSoloPropios() throws Exception {
        when(registroService.findByMascotaPropietarioId(5)).thenReturn(List.of(registro(1)));

        mockMvc.perform(get("/api/registros").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._embedded.registros.length()").value(1));

        verify(registroService).findByMascotaPropietarioId(5);
    }

    @Test
    void findById_duenoPuedeVer() throws Exception {
        when(registroService.findById(1L)).thenReturn(registro(1));

        mockMvc.perform(get("/api/registros/1").with(asUser(Rol.CLIENTE, 5)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostico").value("Gripe"));
    }

    @Test
    void findById_otroCliente_retorna403() throws Exception {
        when(registroService.findById(1L)).thenReturn(registro(1));

        mockMvc.perform(get("/api/registros/1").with(asUser(Rol.CLIENTE, 99)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_trabajadorAsignado_retorna201() throws Exception {
        when(citaService.findById(1L)).thenReturn(cita(1, EstadoCita.CONFIRMADA));
        when(registroService.save(any(Registro.class))).thenAnswer(inv -> {
            Registro r = inv.getArgument(0);
            Cita c = cita(1, EstadoCita.CONFIRMADA);
            r.setId(7);
            r.setMascota(c.getMascota());
            r.setTrabajador(c.getTrabajador());
            return r;
        });

        RegistroRequest request = new RegistroRequest(1, "Gripe", "Reposo", null);
        mockMvc.perform(post("/api/registros")
                        .with(asUser(Rol.VETERINARIO, 20))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.citaId").value(1));
    }

    @Test
    void create_otroStaff_retorna403() throws Exception {
        when(citaService.findById(1L)).thenReturn(cita(1, EstadoCita.CONFIRMADA));

        RegistroRequest request = new RegistroRequest(1, "Gripe", "Reposo", null);
        mockMvc.perform(post("/api/registros")
                        .with(asUser(Rol.RECEPCIONISTA, 30))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_gte_retorna403() throws Exception {
        when(citaService.findById(1L)).thenReturn(cita(1, EstadoCita.CONFIRMADA));

        RegistroRequest request = new RegistroRequest(1, "Gripe", "Reposo", null);
        mockMvc.perform(post("/api/registros")
                        .with(asUser(Rol.GTE_SUCURSAL, 40))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_trabajadorAsignadoModificaDiagnostico() throws Exception {
        when(registroService.findById(1L)).thenReturn(registro(1));
        when(registroService.save(any(Registro.class))).thenAnswer(inv -> inv.getArgument(0));

        RegistroRequest request = new RegistroRequest(1, "Nuevo diagnostico", "Nuevo prognosis", null);
        mockMvc.perform(put("/api/registros/1")
                        .with(asUser(Rol.VETERINARIO, 20))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.diagnostico").value("Nuevo diagnostico"));
    }

    @Test
    void findByCita_sinRegistro_retorna404() throws Exception {
        when(citaService.findById(1L)).thenReturn(cita(1, EstadoCita.CONFIRMADA));
        when(registroService.findByCitaId(1L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/registros/cita/1").with(asUser(Rol.VETERINARIO, 20)))
                .andExpect(status().isNotFound());
    }
}
