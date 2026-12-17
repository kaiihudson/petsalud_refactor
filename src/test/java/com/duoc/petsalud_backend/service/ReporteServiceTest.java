package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.dto.response.ReporteCitasResponse;
import com.duoc.petsalud_backend.dto.response.ReporteClinicoResponse;
import com.duoc.petsalud_backend.dto.response.ReporteProductoTopResponse;
import com.duoc.petsalud_backend.dto.response.ReporteStockResponse;
import com.duoc.petsalud_backend.dto.response.ReporteVentasResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.VacunaRepository;
import com.duoc.petsalud_backend.repository.VentaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Santiago");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);

    @Mock VentaRepository ventaRepository;
    @Mock CitaRepository citaRepository;
    @Mock ProductoRepository productoRepository;
    @Mock VacunaRepository vacunaRepository;
    @Mock RegistroRepository registroRepository;
    @Spy Clock clock = Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);

    @InjectMocks
    ReporteService reporteService;

    @Test
    void resumenVentas_calculaTicketPromedio() {
        when(ventaRepository.resumenPeriodo(any(), any()))
                .thenReturn(new Object[]{new BigDecimal("300.00"), 3L});

        ReporteVentasResponse r = reporteService.resumenVentas(null, null);

        assertThat(r.total()).isEqualByComparingTo("300.00");
        assertThat(r.cantidad()).isEqualTo(3);
        assertThat(r.ticketPromedio()).isEqualByComparingTo("100.00");
    }

    @Test
    void resumenVentas_sinVentas_ticketCero() {
        when(ventaRepository.resumenPeriodo(any(), any()))
                .thenReturn(new Object[]{BigDecimal.ZERO, 0L});

        ReporteVentasResponse r = reporteService.resumenVentas(null, null);

        assertThat(r.ticketPromedio()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void topProductos_mapeaFilas() {
        when(ventaRepository.topProductos(any(), any(), any(Pageable.class)))
                .thenReturn(List.<Object[]>of(new Object[]{1L, "Shampoo", 5L}));

        List<ReporteProductoTopResponse> top = reporteService.topProductos(null, null, 10);

        assertThat(top).hasSize(1);
        assertThat(top.get(0).nombre()).isEqualTo("Shampoo");
        assertThat(top.get(0).cantidad()).isEqualTo(5);
    }

    @Test
    void resumenCitas_agrupaPorEstadoYTipo() {
        Cita c1 = Cita.builder().estado(EstadoCita.COMPLETADA).tipo_servicio(ServiceType.CONSULTA).build();
        Cita c2 = Cita.builder().estado(EstadoCita.AGENDADA).tipo_servicio(ServiceType.CONSULTA).build();
        Cita c3 = Cita.builder().estado(EstadoCita.COMPLETADA).tipo_servicio(ServiceType.BANO).build();
        when(citaRepository.findByHorarioBetween(any(), any())).thenReturn(List.of(c1, c2, c3));

        ReporteCitasResponse r = reporteService.resumenCitas(null, null);

        assertThat(r.total()).isEqualTo(3);
        assertThat(r.porEstado().get(EstadoCita.COMPLETADA)).isEqualTo(2);
        assertThat(r.porTipo().get(ServiceType.CONSULTA)).isEqualTo(2);
    }

    @Test
    void stockBajo_mapeaProductos() {
        Producto p = Producto.builder().id(1).nombre("Collar").stock(2).stockMinimo(5)
                .sucursal(Sucursal.builder().direccion("Centro").build()).build();
        when(productoRepository.findStockBajo()).thenReturn(List.of(p));

        List<ReporteStockResponse> stock = reporteService.stockBajo();

        assertThat(stock).hasSize(1);
        assertThat(stock.get(0).sucursal()).isEqualTo("Centro");
        assertThat(stock.get(0).stockMinimo()).isEqualTo(5);
    }

    @Test
    void clinicoProximo_cuentaVentana30Dias() {
        LocalDate hoy = LocalDate.now(clock);
        when(vacunaRepository.findByProximaDosisBetween(eq(hoy), eq(hoy.plusDays(30))))
                .thenReturn(List.of(new com.duoc.petsalud_backend.entity.Vacuna(),
                        new com.duoc.petsalud_backend.entity.Vacuna()));
        when(registroRepository.findByProximaConsultaBetween(eq(hoy), eq(hoy.plusDays(30))))
                .thenReturn(List.of(new com.duoc.petsalud_backend.entity.Registro()));

        ReporteClinicoResponse r = reporteService.clinicoProximo();

        assertThat(r.vacunasProximas()).isEqualTo(2);
        assertThat(r.controlesProximos()).isEqualTo(1);
    }
}
