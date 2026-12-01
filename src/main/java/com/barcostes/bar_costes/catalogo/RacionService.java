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
        try {
            Racion racion = repository.saveAndFlush(
                    new Racion(producto, nombre, request.cantidad(), request.unidadMedida()));
            return RacionResponse.from(racion);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException(mensaje);
        }
    }

    @Transactional
    public void borrar(Integer idProducto, Integer idRacion) {
        // Se comprueba que la ración pertenece a ESE producto: si no, cualquiera podría
        // borrar raciones de otro producto cambiando el id de la URL (IDOR, insecure
        // direct object reference). Respondemos 404 en ambos casos.
        Racion racion = repository.findById(idRacion)
                .filter(r -> r.getProducto().getId().equals(idProducto))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe la ración " + idRacion + " en el producto " + idProducto));
        repository.delete(racion);
    }

    private Producto comprobarProducto(Integer idProducto) {
        return productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el producto con id " + idProducto));
    }
}
