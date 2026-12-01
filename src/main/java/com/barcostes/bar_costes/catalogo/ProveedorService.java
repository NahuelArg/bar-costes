package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.ConflictoException;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;

@Service
public class ProveedorService {

    private final ProveedorRepository repository;
    private final PrecioRepository precioRepository;

    public ProveedorService(ProveedorRepository repository, PrecioRepository precioRepository) {
        this.repository = repository;
        this.precioRepository = precioRepository;
    }

    @Transactional(readOnly = true)
    public List<ProveedorResponse> listar() {
        return repository.findAll().stream()
                .map(ProveedorResponse::from)
                .toList();
    }

    @Transactional
    public ProveedorResponse crear(ProveedorRequest request) {
        // No hay referencias que comprobar: los datos ya vienen validados por @Valid.
        // save() hace el INSERT y devuelve la entidad con el id generado por la BD.
        Proveedor proveedor = repository.save(new Proveedor(request.nombre().trim(), request.tipo()));
        return ProveedorResponse.from(proveedor);
    }

    @Transactional(readOnly = true)
    public ProveedorResponse obtener(Integer id) {
        return ProveedorResponse.from(buscar(id));
    }

    @Transactional
    public ProveedorResponse actualizar(Integer id, ProveedorRequest request) {
        Proveedor proveedor = buscar(id);
        proveedor.actualizar(request.nombre().trim(), request.tipo());
        return ProveedorResponse.from(proveedor);
    }

    /** No se borra un proveedor con precios: se perdería el historial. 409 con el motivo. */
    @Transactional
    public void borrar(Integer id) {
        Proveedor proveedor = buscar(id);
        long precios = precioRepository.countByProveedorId(id);
        if (precios > 0) {
            throw new ConflictoException("No se puede borrar '" + proveedor.getNombre() + "': tiene "
                    + precios + " precio(s). Bórralos antes.");
        }
        repository.delete(proveedor);
    }

    private Proveedor buscar(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el proveedor con id " + id));
    }
}
