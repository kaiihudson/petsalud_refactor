package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.dto.response.ReporteCitasResponse;
import com.duoc.petsalud_backend.dto.response.ReporteClinicoResponse;
import com.duoc.petsalud_backend.dto.response.ReporteProductoTopResponse;
import com.duoc.petsalud_backend.dto.response.ReporteStockResponse;
import com.duoc.petsalud_backend.dto.response.ReporteVentasResponse;
import com.duoc.petsalud_backend.entity.Cita;
import com.duoc.petsalud_backend.entity.EstadoCita;
import com.duoc.petsalud_backend.entity.ServiceType;
import com.duoc.petsalud_backend.repository.CitaRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.VacunaRepository;
import com.duoc.petsalud_backend.repository.VentaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ReporteService {

    private static final int DIAS_POR_DEFECTO = 30;
    private static final int DIAS_CLINICO = 30;

    private final VentaRepository ventaRepository;
    private final CitaRepository citaRepository;
    private final ProductoRepository productoRepository;
    private final VacunaRepository vacunaRepository;
    private final RegistroRepository registroRepository;
    private final Clock clock;

    public ReporteService(VentaRepository ventaRepository, CitaRepository citaRepository,
                          ProductoRepository productoRepository, VacunaRepository vacunaRepository,
                          RegistroRepository registroRepository, Clock clock) {
        this.ventaRepository = ventaRepository;
        this.citaRepository = citaRepository;
        this.productoRepository = productoRepository;
        this.vacunaRepository = vacunaRepository;
        this.registroRepository = registroRepository;
        this.clock = clock;
    }

    public ReporteVentasResponse resumenVentas(LocalDate desde, LocalDate hasta) {
        LocalDateTime ini = inicio(desde);
        LocalDateTime fin = fin(hasta);
        Object[] row = ventaRepository.resumenPeriodo(ini, fin);
        BigDecimal total = (BigDecimal) row[0];
        long cantidad = (Long) row[1];
        BigDecimal ticket = cantidad == 0 ? BigDecimal.ZERO
                : total.divide(BigDecimal.valueOf(cantidad), 2, RoundingMode.HALF_UP);
        return new ReporteVentasResponse(total, cantidad, ticket);
    }

    public List<ReporteProductoTopResponse> topProductos(LocalDate desde, LocalDate hasta, int limite) {
        LocalDateTime ini = inicio(desde);
        LocalDateTime fin = fin(hasta);
        return ventaRepository.topProductos(ini, fin, PageRequest.of(0, limite)).stream()
                .map(row -> new ReporteProductoTopResponse(
                        (Long) row[0], (String) row[1], (Long) row[2]))
                .toList();
    }

    public ReporteCitasResponse resumenCitas(LocalDate desde, LocalDate hasta) {
        List<Cita> citas = citaRepository.findByHorarioBetween(inicio(desde), fin(hasta));
        Map<EstadoCita, Long> porEstado = citas.stream()
                .collect(Collectors.groupingBy(Cita::getEstado, Collectors.counting()));
        Map<ServiceType, Long> porTipo = citas.stream()
                .collect(Collectors.groupingBy(Cita::getTipo_servicio, Collectors.counting()));
        return new ReporteCitasResponse(citas.size(), porEstado, porTipo);
    }

    public List<ReporteStockResponse> stockBajo() {
        return productoRepository.findStockBajo().stream()
                .map(p -> new ReporteStockResponse(p.getId(), p.getNombre(), p.getStock(),
                        p.getStockMinimo(), p.getSucursal().getDireccion()))
                .toList();
    }

    public ReporteClinicoResponse clinicoProximo() {
        LocalDate hoy = LocalDate.now(clock);
        LocalDate limite = hoy.plusDays(DIAS_CLINICO);
        long vacunas = vacunaRepository.findByProximaDosisBetween(hoy, limite).size();
        long controles = registroRepository.findByProximaConsultaBetween(hoy, limite).size();
        return new ReporteClinicoResponse(vacunas, controles);
    }

    private LocalDateTime inicio(LocalDate desde) {
        return (desde != null ? desde : LocalDate.now(clock).minusDays(DIAS_POR_DEFECTO))
                .atStartOfDay();
    }

    private LocalDateTime fin(LocalDate hasta) {
        return (hasta != null ? hasta : LocalDate.now(clock)).plusDays(1).atStartOfDay();
    }
}
