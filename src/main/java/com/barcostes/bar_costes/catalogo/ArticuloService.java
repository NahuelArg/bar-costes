package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.ConflictoException;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;

@Service
public class ArticuloService {

    private final ArticuloRepository repository;
    private final ProductoRepository productoRepository;
    private final PrecioRepository precioRepository;

    public ArticuloService(ArticuloRepository repository, ProductoRepository productoRepository,
                           PrecioRepository precioRepository) {
        this.repository = repository;
        this.productoRepository = productoRepository;
        this.precioRepository = precioRepository;
    }

    @Transactional(readOnly = true)
    public List<ArticuloResponse> listar() {
        // findAll() usa @EntityGraph: articulos + productos en una sola consulta.
        // La conversión a DTO ocurre DENTRO de la transacción, así que es seguro
        // leer el producto aunque la relación sea LAZY.
        return repository.findAll().stream()
                .map(ArticuloResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ArticuloResponse obtener(Integer id) {
        // Aquí el id viene en la URL (/api/articulos/{id}): si no existe, el recurso
        // pedido no existe -> 404 Not Found.
        return repository.findById(id)
                .map(ArticuloResponse::from)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el articulo con id " + id));
    }

    @Transactional
    public ArticuloResponse crear(ArticuloRequest request) {
        // Aquí el id viene en el CUERPO: la URL (/api/articulos) sí existe, lo que está
        // mal son los datos enviados -> 400 Bad Request. Esa es la diferencia con obtener().
        Producto producto = productoRepository.findById(request.idProducto())
                .orElseThrow(() -> new ReferenciaInvalidaException("idProducto",
                        "No existe el producto con id " + request.idProducto()));
        producto.adoptarUnidad(request.unidadMedida(), "unidadMedida");

        Articulo articulo = repository.save(new Articulo(
                producto,
                request.formato().trim(),
                request.unidadesPorFormato(),
                request.contenidoPorUnidad(),
                request.unidadMedida()));
        return ArticuloResponse.from(articulo);
    }

    @Transactional
    public ArticuloResponse actualizar(Integer id, ArticuloRequest request) {
        Articulo articulo = buscar(id);
        Producto anterior = articulo.getProducto();
        Producto producto = productoRepository.findById(request.idProducto())
                .orElseThrow(() -> new ReferenciaInvalidaException("idProducto",
                        "No existe el producto con id " + request.idProducto()));
        boolean mismoProducto = producto.getId().equals(anterior.getId());
        if (mismoProducto) {
            // Si este artículo es su único uso, se puede corregir la unidad (-1 = sin contarlo a él).
            producto.liberarUnidad(productoRepository.contarUsos(producto.getId()) - 1);
        }
        producto.adoptarUnidad(request.unidadMedida(), "unidadMedida");
        articulo.actualizar(producto, request.formato().trim(), request.unidadesPorFormato(),
                request.contenidoPorUnidad(), request.unidadMedida());
        if (!mismoProducto) {
            // El artículo se ha movido a otro producto: el anterior puede haberse quedado sin usos.
            anterior.liberarUnidad(productoRepository.contarUsos(anterior.getId()));
        }
        return ArticuloResponse.from(articulo);
    }

    @Transactional
    public void borrar(Integer id) {
        Articulo articulo = buscar(id);
        // Los albaranes son el historial de lo comprado (y el inventario lo suma): no se
        // borran en cascada. Si el formato aparece en alguno, 409 con el motivo.
        long lineas = repository.contarLineasAlbaran(id);
        if (lineas > 0) {
            throw new ConflictoException("No se puede borrar el formato '" + articulo.getFormato()
                    + "': aparece en " + lineas + " línea(s) de albarán, que son el historial de compras.");
        }
        // Decidido por Nahuel (2026-12-19): borrar un formato borra también sus precios.
        // Antes había que borrar los precios uno a uno; el frontend ya avisa en la confirmación.
        // Todo va en la misma transacción: si algo falla, no se borra nada.
        precioRepository.deleteByArticuloId(id);
        repository.delete(articulo);
        articulo.getProducto().liberarUnidad(productoRepository.contarUsos(articulo.getProducto().getId()));
    }

    private Articulo buscar(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el articulo con id " + id));
    }
}
