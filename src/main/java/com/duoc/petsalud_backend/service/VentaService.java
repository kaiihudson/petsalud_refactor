package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Venta;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.DetalleVentaRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.RegistroRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import com.duoc.petsalud_backend.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class VentaService {

    private final VentaRepository ventaRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final UsuarioRepository usuarioRepository;
    private final RegistroRepository registroRepository;
    private final ProductoRepository productoRepository;
    private final Clock clock;

    public VentaService(VentaRepository ventaRepository,
                        DetalleVentaRepository detalleVentaRepository,
                        UsuarioRepository usuarioRepository,
                        RegistroRepository registroRepository,
                        ProductoRepository productoRepository,
                        Clock clock) {
        this.ventaRepository = ventaRepository;
        this.detalleVentaRepository = detalleVentaRepository;
        this.usuarioRepository = usuarioRepository;
        this.registroRepository = registroRepository;
        this.productoRepository = productoRepository;
        this.clock = clock;
    }

    public List<Venta> findAll() {
        return ventaRepository.findAll();
    }

    public Venta findById(long id) {
        return ventaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta no encontrada: " + id));
    }

    public List<Venta> findByClienteId(long clienteId) {
        return ventaRepository.findByClienteId(clienteId);
    }

    public List<Venta> findByRegistroId(long registroId) {
        return ventaRepository.findByRegistroId(registroId);
    }

    public List<DetalleVenta> findDetallesByVentaId(long ventaId) {
        return detalleVentaRepository.findByVentaId(ventaId);
    }

    @Transactional
    public Venta save(Venta venta) {
        Usuario cliente = usuarioRepository.findById(venta.getCliente().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado: " + venta.getCliente().getId()));
        venta.setCliente(cliente);

        if (venta.getRegistro() != null) {
            Registro registro = registroRepository.findById(venta.getRegistro().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Registro no encontrado: " + venta.getRegistro().getId()));
            venta.setRegistro(registro);
        }

        List<DetalleVenta> detalles = new ArrayList<>(venta.getDetalles());
        venta.getDetalles().clear();
        for (DetalleVenta detalle : detalles) {
            Producto producto = productoRepository.findById(detalle.getProducto().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + detalle.getProducto().getId()));
            detalle.setProducto(producto);
            detalle.setVenta(venta);
            venta.getDetalles().add(detalle);
        }

        venta.setTotal(calcularTotal(venta.getDetalles()));

        LocalDateTime now = LocalDateTime.now(clock);
        if (venta.getId() == 0) {
            venta.setCreatedAt(now);
            venta.setFecha(now);
        }
        venta.setUpdatedAt(now);
        return ventaRepository.save(venta);
    }

    private BigDecimal calcularTotal(List<DetalleVenta> detalles) {
        return detalles.stream()
                .map(d -> d.getPrecioUnitario().multiply(BigDecimal.valueOf(d.getCantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public void deleteById(long id) {
        Venta venta = findById(id);
        ventaRepository.delete(venta);
    }
}
