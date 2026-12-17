package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.DetalleVenta;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Registro;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.entity.Venta;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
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
    private final UsuarioRepository usuarioRepository;
    private final RegistroRepository registroRepository;
    private final ProductoRepository productoRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public VentaService(VentaRepository ventaRepository,
                        UsuarioRepository usuarioRepository,
                        RegistroRepository registroRepository,
                        ProductoRepository productoRepository,
                        NotificacionService notificacionService,
                        Clock clock) {
        this.ventaRepository = ventaRepository;
        this.usuarioRepository = usuarioRepository;
        this.registroRepository = registroRepository;
        this.productoRepository = productoRepository;
        this.notificacionService = notificacionService;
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
        if (detalles.isEmpty()) {
            throw new IllegalArgumentException("La venta debe tener al menos un detalle");
        }
        venta.getDetalles().clear();

        BigDecimal total = BigDecimal.ZERO;
        for (DetalleVenta detalle : detalles) {
            Producto producto = productoRepository.findById(detalle.getProducto().getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + detalle.getProducto().getId()));
            if (producto.getStock() < detalle.getCantidad()) {
                throw new IllegalStateException(
                        "Stock insuficiente para el producto " + producto.getId()
                                + " (disponible: " + producto.getStock() + ", solicitado: " + detalle.getCantidad() + ")");
            }
            producto.setStock(producto.getStock() - detalle.getCantidad());
            productoRepository.save(producto);
            notificacionService.alertarStockSiCorresponde(producto);

            if (detalle.getPrecioUnitario() == null) {
                detalle.setPrecioUnitario(producto.getPrecio());
            }
            detalle.setProducto(producto);
            detalle.setVenta(venta);
            venta.getDetalles().add(detalle);
            total = total.add(detalle.getPrecioUnitario().multiply(BigDecimal.valueOf(detalle.getCantidad())));
        }
        venta.setTotal(total);

        LocalDateTime now = LocalDateTime.now(clock);
        venta.setCreatedAt(now);
        venta.setUpdatedAt(now);
        venta.setFecha(now);
        Venta saved = ventaRepository.save(venta);
        notificacionService.notificar(cliente, TipoNotificacion.VENTA_REALIZADA,
                "Se registró una venta por " + total);
        return saved;
    }
}
