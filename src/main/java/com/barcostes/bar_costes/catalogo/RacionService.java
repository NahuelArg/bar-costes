package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.ConflictoException;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;

@Service
public class RacionService {

    private final RacionRepository repository;
    private final ProductoRepository productoRepository;

    public RacionService(RacionRepository repository, ProductoRepository productoRepository) {
        this.repository = repository;
        this.productoRepository = productoRepository;
    }

    @Transactional(readOnly = true)
    public List<RacionResponse> listar(Integer idProducto) {
        comprobarProducto(idProducto); // 404 si el producto no existe (no una lista vacía engañosa)
        return repository.findByProductoIdOrderByCantidadDesc(idProducto).stream()
                .map(RacionResponse::from)
                .toList();
    }

    @Transactional
    public RacionResponse crear(Integer idProducto, RacionRequest request) {
        Producto producto = comprobarProducto(idProducto);
        String nombre = request.nombre().trim();

        // Mismo patrón que en PrecioService: comprobación previa para dar un mensaje
        // claro + la restricción UNIQUE de la BD como garantía ante peticiones simultáneas.
        String mensaje = "El producto ya tiene una ración llamada '" + nombre + "'";
        if (repository.existsByProductoIdAndNombreIgnoreCase(idProducto, nombre)) {
            throw new ConflictoException(mensaje);
        }
        producto.adoptarUnidad(request.unidadMedida(), "unidadMedida");
        try {
            Racion racion = repository.saveAndFlush(
                    new Racion(producto, nombre, request.cantidad(), request.unidadMedida()));
            return RacionResponse.from(racion);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException(mensaje);
        }
    }

    @Transactional(readOnly = true)
    public RacionResponse obtener(Integer idProducto, Integer idRacion) {
        return RacionResponse.from(buscar(idProducto, idRacion));
    }

    @Transactional
    public RacionResponse actualizar(Integer idProducto, Integer idRacion, RacionRequest request) {
        Racion racion = buscar(idProducto, idRacion);
        String nombre = request.nombre().trim();
        // Renombrar "Caña" a "Zurito" cuando ya existe "Zurito" -> 409 (excluimos la propia).
        if (repository.existsByProductoIdAndNombreIgnoreCaseAndIdNot(idProducto, nombre, idRacion)) {
            throw new ConflictoException("El producto ya tiene otra ración llamada '" + nombre + "'");
        }
        Producto producto = racion.getProducto();
        producto.liberarUnidad(productoRepository.contarUsos(producto.getId()) - 1);
        producto.adoptarUnidad(request.unidadMedida(), "unidadMedida");
        racion.actualizar(nombre, request.cantidad(), request.unidadMedida());
        return RacionResponse.from(racion);
    }

    @Transactional
    public void borrar(Integer idProducto, Integer idRacion) {
        Racion racion = buscar(idProducto, idRacion);
        repository.delete(racion);
        racion.getProducto().liberarUnidad(productoRepository.contarUsos(idProducto));
    }

    /**
     * Busca la ración comprobando que pertenece a ESE producto: si no, cualquiera podría
     * leer, editar o borrar raciones de otro producto cambiando el id de la URL (IDOR,
     * insecure direct object reference). Respondemos 404 en ambos casos.
     * Lo usan obtener, actualizar y borrar: la comprobación vive en un solo sitio.
     */
    private Racion buscar(Integer idProducto, Integer idRacion) {
        return repository.findById(idRacion)
                .filter(r -> r.getProducto().getId().equals(idProducto))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe la ración " + idRacion + " en el producto " + idProducto));
    }

    private Producto comprobarProducto(Integer idProducto) {
        return productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el producto con id " + idProducto));
    }
}
