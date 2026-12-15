package com.duoc.petsalud_backend.service;

import com.duoc.petsalud_backend.entity.Sucursal;
import com.duoc.petsalud_backend.exception.ResourceNotFoundException;
import com.duoc.petsalud_backend.repository.GerenteRepository;
import com.duoc.petsalud_backend.repository.ProductoRepository;
import com.duoc.petsalud_backend.repository.SucursalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class SucursalService {

    private final SucursalRepository sucursalRepository;
    private final ProductoRepository productoRepository;
    private final GerenteRepository gerenteRepository;

    public SucursalService(SucursalRepository sucursalRepository,
                           ProductoRepository productoRepository,
                           GerenteRepository gerenteRepository) {
        this.sucursalRepository = sucursalRepository;
        this.productoRepository = productoRepository;
        this.gerenteRepository = gerenteRepository;
    }

    public List<Sucursal> findAll() {
        return sucursalRepository.findAll();
    }

    public Sucursal findById(long id) {
        return sucursalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Sucursal no encontrada: " + id));
    }

    @Transactional
    public Sucursal save(Sucursal sucursal) {
        return sucursalRepository.save(sucursal);
    }

    @Transactional
    public void deleteById(long id) {
        Sucursal sucursal = findById(id);
        boolean tieneProductos = !productoRepository.findBySucursalId(id).isEmpty();
        boolean tieneGerentes = !gerenteRepository.findBySucursalId(id).isEmpty();
        if (tieneProductos || tieneGerentes) {
            throw new IllegalStateException("No se puede eliminar la sucursal: tiene productos o gerentes asociados");
        }
        sucursalRepository.delete(sucursal);
    }
}
