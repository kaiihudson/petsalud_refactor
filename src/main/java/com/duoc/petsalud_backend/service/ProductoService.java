package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.CategoriaProducto;
import com.duoc.petsalud_backend.entity.Producto;
import com.duoc.petsalud_backend.entity.Proveedor;
import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.DetalleVentaRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.ProveedorRepository;
import com.duoc.petsalud_backend.repository.SucursalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final ProveedorRepository proveedorRepository;
    private final SucursalRepository sucursalRepository;
    private final DetalleVentaRepository detalleVentaRepository;
    private final NotificacionService notificacionService;
    private final Clock clock;

    public ProductoService(ProductoRepository productoRepository,
                           ProveedorRepository proveedorRepository,
                           SucursalRepository sucursalRepository,
                           DetalleVentaRepository detalleVentaRepository,
                           NotificacionService notificacionService,
                           Clock clock) {
        this.productoRepository = productoRepository;
        this.proveedorRepository = proveedorRepository;
        this.sucursalRepository = sucursalRepository;
        this.detalleVentaRepository = detalleVentaRepository;
        this.notificacionService = notificacionService;
        this.clock = clock;
    }

    public List<Producto> findAll() {
        return productoRepository.findAll();
    }

    public Producto findById(long id) {
        return productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado: " + id));
    }

    public List<Producto> findBySucursalId(long sucursalId) {
        return productoRepository.findBySucursalId(sucursalId);
    }

    public List<Producto> findByProveedorId(long proveedorId) {
        return productoRepository.findByProveedorId(proveedorId);
    }

    public List<Producto> findByCategoria(CategoriaProducto categoria) {
        return productoRepository.findByCategoria(categoria);
    }

    @Transactional
    public Producto save(Producto producto) {
        Proveedor proveedor = proveedorRepository.findById(producto.getProveedor().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Proveedor no encontrado: " + producto.getProveedor().getId()));
        Sucursal sucursal = sucursalRepository.findById(producto.getSucursal().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Sucursal no encontrada: " + producto.getSucursal().getId()));
        producto.setProveedor(proveedor);
        producto.setSucursal(sucursal);
        if (producto.getStockMinimo() <= 0) {
            throw new IllegalArgumentException("stockMinimo es obligatorio y debe ser mayor a 0");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (producto.getId() == 0) {
            producto.setCreatedAt(now);
        }
        producto.setUpdatedAt(now);
        Producto saved = productoRepository.save(producto);
        notificacionService.alertarStockSiCorresponde(saved);
        return saved;
    }

    @Transactional
    public Producto ajustarStock(long id, int cantidad) {
        Producto producto = findById(id);
        int nuevoStock = producto.getStock() + cantidad;
        if (nuevoStock < 0) {
            throw new IllegalStateException("Stock resultante no puede ser negativo: " + nuevoStock);
        }
        producto.setStock(nuevoStock);
        producto.setUpdatedAt(LocalDateTime.now(clock));
        Producto saved = productoRepository.save(producto);
        notificacionService.alertarStockSiCorresponde(saved);
        return saved;
    }

    @Transactional
    public void deleteById(long id) {
        Producto producto = findById(id);
        if (!detalleVentaRepository.findByProductoId(id).isEmpty()) {
            throw new IllegalStateException("No se puede eliminar el producto: tiene ventas asociadas");
        }
        productoRepository.delete(producto);
    }
}
