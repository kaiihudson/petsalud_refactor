package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Gerente;
import com.duoc.petsalud_backend.entity.Notificacion;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Rol;
import com.duoc.petsalud_backend.entity.TipoNotificacion;
import com.duoc.petsalud_backend.entity.Usuario;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.GerenteRepository;
import com.duoc.petsalud_backend.repository.NotificacionRepository;
import com.duoc.petsalud_backend.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class NotificacionService {

    private final NotificacionRepository notificacionRepository;
    private final UsuarioRepository usuarioRepository;
    private final GerenteRepository gerenteRepository;
    private final Clock clock;

    public NotificacionService(NotificacionRepository notificacionRepository,
                                UsuarioRepository usuarioRepository,
                                GerenteRepository gerenteRepository,
                                Clock clock) {
        this.notificacionRepository = notificacionRepository;
        this.usuarioRepository = usuarioRepository;
        this.gerenteRepository = gerenteRepository;
        this.clock = clock;
    }

    public Page<Notificacion> findByUsuarioId(long usuarioId, Pageable pageable) {
        return notificacionRepository.findByUsuarioIdOrderByCreatedAtDesc(usuarioId, pageable);
    }

    public boolean yaNotificado(long usuarioId, TipoNotificacion tipo, String fragmento) {
        return notificacionRepository.existsByUsuarioIdAndTipoAndMensajeContaining(usuarioId, tipo, fragmento);
    }

    @Transactional
    public Notificacion notificar(Usuario usuario, TipoNotificacion tipo, String mensaje) {
        Notificacion notificacion = Notificacion.builder()
                .usuario(usuario)
                .tipo(tipo)
                .mensaje(mensaje)
                .createdAt(LocalDateTime.now(clock))
                .build();
        return notificacionRepository.save(notificacion);
    }

    @Transactional
    public int marcarTodasLeidas(long usuarioId) {
        return notificacionRepository.marcarTodasLeidas(usuarioId);
    }

    @Transactional
    public Notificacion marcarLeida(long id, long usuarioId) {
        Notificacion notificacion = notificacionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada: " + id));
        if (notificacion.getUsuario().getId() != usuarioId) {
            throw new ResourceNotFoundException("Notificación no encontrada: " + id);
        }
        notificacion.setLeida(true);
        return notificacionRepository.save(notificacion);
    }

    @Transactional
    public int notificarMasiva(String mensaje) {
        List<Usuario> clientes = usuarioRepository.findByRolAndActivoTrue(Rol.CLIENTE);
        for (Usuario cliente : clientes) {
            notificar(cliente, TipoNotificacion.PROMOCION, mensaje);
        }
        return clientes.size();
    }

    @Transactional
    public void alertarStockSiCorresponde(Producto producto) {
        int minimo = producto.getStockMinimo();
        if (minimo <= 0) {
            return;
        }
        int stock = producto.getStock();
        if (stock > minimo) {
            return;
        }
        int critico = (minimo + 1) / 2;
        boolean esCritico = stock <= critico;
        TipoNotificacion tipo = esCritico ? TipoNotificacion.STOCK_CRITICO : TipoNotificacion.STOCK_BAJO;
        String mensaje = "Stock " + (esCritico ? "crítico" : "bajo") + " en producto "
                + producto.getNombre() + " (" + producto.getSucursal().getDireccion() + "): quedan " + stock + " unidades";

        for (Gerente gerente : gerenteRepository.findBySucursalIdAndActivoTrue(producto.getSucursal().getId())) {
            notificar(gerente, tipo, mensaje);
        }
        for (Usuario inventario : usuarioRepository.findByRolAndActivoTrue(Rol.INVENTARIO)) {
            notificar(inventario, tipo, mensaje);
        }
        if (esCritico) {
            String reponer = "Reponer stock crítico: " + producto.getNombre()
                    + " (" + producto.getSucursal().getDireccion() + ") quedan " + stock + " unidades";
            for (Rol rol : List.of(Rol.GTE_GRAL, Rol.ADMINISTRADOR)) {
                for (Usuario jefe : usuarioRepository.findByRolAndActivoTrue(rol)) {
                    notificar(jefe, TipoNotificacion.STOCK_CRITICO, reponer);
                }
            }
        }
    }
}
