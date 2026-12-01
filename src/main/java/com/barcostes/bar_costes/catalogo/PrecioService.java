package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.ConflictoException;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;

@Service
public class PrecioService {

    private final PrecioRepository repository;
    private final ArticuloRepository articuloRepository;
    private final ProveedorRepository proveedorRepository;

    public PrecioService(PrecioRepository repository,
                         ArticuloRepository articuloRepository,
                         ProveedorRepository proveedorRepository) {
        this.repository = repository;
        this.articuloRepository = articuloRepository;
        this.proveedorRepository = proveedorRepository;
    }

    @Transactional
    public PrecioResponse crear(PrecioRequest request) {
        // 1) Las referencias deben existir; si no, 400 indicando qué campo falla.
        Articulo articulo = articuloRepository.findById(request.idArticulo())
                .orElseThrow(() -> new ReferenciaInvalidaException("idArticulo",
                        "No existe el articulo con id " + request.idArticulo()));
        Proveedor proveedor = proveedorRepository.findById(request.idProveedor())
                .orElseThrow(() -> new ReferenciaInvalidaException("idProveedor",
                        "No existe el proveedor con id " + request.idProveedor()));

        String mensajeDuplicado = "Ya existe un precio para el articulo " + articulo.getId()
                + " del proveedor " + proveedor.getId() + " en la fecha " + request.fecha();

        // 2) Comprobación previa del duplicado: cubre el caso normal con un mensaje claro
        //    y evita intentar un INSERT que sabemos que va a fallar.
        if (repository.existsByArticuloIdAndProveedorIdAndFecha(articulo.getId(), proveedor.getId(), request.fecha())) {
            throw new ConflictoException(mensajeDuplicado);
        }

        // 3) Condición de carrera (race condition): si llegan dos peticiones iguales a la
        //    vez, las dos pueden pasar el paso 2 antes de que ninguna inserte. La garantía
        //    real es la restricción UNIQUE de la base de datos: una de las dos falla aquí.
        //
        //    saveAndFlush (en vez de save) fuerza a ejecutar el INSERT ya mismo. Con save,
        //    Hibernate podría retrasarlo hasta el commit, y el error saltaría fuera de este
        //    try/catch, demasiado tarde para traducirlo a nuestro mensaje.
        try {
            Precio precio = repository.saveAndFlush(
                    new Precio(articulo, proveedor, request.fecha(), request.importe()));
            return PrecioResponse.from(precio);
        } catch (DataIntegrityViolationException e) {
            // Traducimos el error técnico de la BD a un error de negocio -> 409 Conflict.
            throw new ConflictoException(mensajeDuplicado);
        }
    }

    /** Historial con filtros opcionales (null = sin filtrar por ese campo). */
    @Transactional(readOnly = true)
    public List<PrecioResponse> listar(Integer idArticulo, Integer idProveedor) {
        return repository.buscar(idArticulo, idProveedor).stream()
                .map(PrecioResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PrecioResponse obtener(Integer id) {
        return PrecioResponse.from(buscar(id));
    }

    @Transactional
    public PrecioResponse actualizar(Integer id, PrecioRequest request) {
        Precio precio = buscar(id);
        Articulo articulo = articuloRepository.findById(request.idArticulo())
                .orElseThrow(() -> new ReferenciaInvalidaException("idArticulo",
                        "No existe el articulo con id " + request.idArticulo()));
        Proveedor proveedor = proveedorRepository.findById(request.idProveedor())
                .orElseThrow(() -> new ReferenciaInvalidaException("idProveedor",
                        "No existe el proveedor con id " + request.idProveedor()));
        // Mismo par y fecha que OTRO precio -> 409 (excluimos el propio con "IdNot").
        if (repository.existsByArticuloIdAndProveedorIdAndFechaAndIdNot(
                articulo.getId(), proveedor.getId(), request.fecha(), id)) {
            throw new ConflictoException("Ya existe otro precio para el articulo " + articulo.getId()
                    + " del proveedor " + proveedor.getId() + " en la fecha " + request.fecha());
        }
        precio.actualizar(articulo, proveedor, request.fecha(), request.importe());
        return PrecioResponse.from(precio);
    }

    @Transactional
    public void borrar(Integer id) {
        repository.delete(buscar(id));
    }

    private Precio buscar(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el precio con id " + id));
    }
}
