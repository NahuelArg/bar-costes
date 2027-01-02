package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.ConflictoException;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;

/**
 * Capa de servicio (service layer): contiene la lógica de negocio y define
 * los límites de las transacciones. El controlador no habla con el repositorio
 * directamente; así la lógica es reutilizable y fácil de probar.
 */
@Service
public class ProductoService {

    private final ProductoRepository repository;
    private final TipoIvaRepository tipoIvaRepository;
    private final ArticuloRepository articuloRepository;
    private final RacionRepository racionRepository;
    private final PrecioRepository precioRepository;

    // Inyección de dependencias por constructor (constructor injection): Spring pasa
    // los repositorios al crear el servicio. Es la forma recomendada frente a
    // @Autowired en atributos: los campos pueden ser final y el test es trivial.
    public ProductoService(ProductoRepository repository, TipoIvaRepository tipoIvaRepository,
                           ArticuloRepository articuloRepository, RacionRepository racionRepository,
                           PrecioRepository precioRepository) {
        this.repository = repository;
        this.tipoIvaRepository = tipoIvaRepository;
        this.articuloRepository = articuloRepository;
        this.racionRepository = racionRepository;
        this.precioRepository = precioRepository;
    }

    // readOnly = true: optimización (Hibernate no comprueba cambios al terminar)
    // y deja claro que este método no escribe.
    @Transactional(readOnly = true)
    public List<ProductoResponse> listar() {
        return repository.findAll().stream()
                .map(ProductoResponse::from)
                .toList();
    }

    // @Transactional: todo el método es una única transacción. Si se lanza una
    // RuntimeException, se hace rollback (se deshace todo lo escrito).
    @Transactional
    public ProductoResponse crear(ProductoRequest request) {
        // findById devuelve Optional: obliga a decidir qué pasa si no existe.
        // Si el tipo de IVA no existe, es un error del cliente -> 400 (no 500).
        TipoIva tipoIva = tipoIvaRepository.findById(request.idTipoIva())
                .orElseThrow(() -> new ReferenciaInvalidaException("idTipoIva",
                        "No existe el tipo de IVA con id " + request.idTipoIva()));

        // trim() quita espacios al principio y al final ("  Cerveza " -> "Cerveza").
        Producto producto = repository.save(new Producto(request.nombre().trim(), tipoIva, request.categoria()));
        return ProductoResponse.from(producto);
    }

    /**
     * Cambia la merma estimada. No hace falta llamar a save(): la entidad leída con
     * findById está "gestionada" (managed) por Hibernate dentro de la transacción, y al
     * terminar el método detecta el cambio y hace el UPDATE solo (dirty checking).
     */
    @Transactional
    public ProductoResponse cambiarMerma(Integer idProducto, MermaRequest request) {
        Producto producto = repository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el producto con id " + idProducto));
        producto.cambiarMerma(request.mermaPorcentaje());
        return ProductoResponse.from(producto);
    }

    @Transactional
    public ProductoResponse indicarUnidadesPorKilo(Integer idProducto, UnidadesPorKiloRequest request) {
        Producto producto = buscar(idProducto);
        producto.indicarUnidadesPorKilo(request.unidadesPorKilo(), articuloRepository.existsByProductoId(idProducto));
        return ProductoResponse.from(producto);
    }

    @Transactional
    public void quitarUnidadesPorKilo(Integer idProducto) {
        Producto producto = buscar(idProducto);
        // Sin el dato, esas raciones y recetas se quedarían sin coste.
        if (repository.seGastaPorUnidades(idProducto)) {
            throw new ConflictoException("No se puede quitar: '" + producto.getNombre()
                    + "' se cuenta por unidades en alguna ración o receta");
        }
        producto.quitarUnidadesPorKilo();
        producto.liberarUnidad(repository.contarUsos(idProducto));
    }

    @Transactional(readOnly = true)
    public ProductoResponse obtener(Integer id) {
        return ProductoResponse.from(buscar(id));
    }

    @Transactional
    public ProductoResponse actualizar(Integer id, ProductoRequest request) {
        Producto producto = buscar(id);
        TipoIva tipoIva = tipoIvaRepository.findById(request.idTipoIva())
                .orElseThrow(() -> new ReferenciaInvalidaException("idTipoIva",
                        "No existe el tipo de IVA con id " + request.idTipoIva()));
        producto.actualizar(request.nombre().trim(), tipoIva, request.categoria()); // dirty checking: UPDATE al terminar
        return ProductoResponse.from(producto);
    }

    /**
     * Borra el producto y sus raciones. No se permite si tiene artículos (perderíamos
     * su historial de precios) o si se usa en alguna receta: 409 con el motivo.
     */
    @Transactional
    public void borrar(Integer id) {
        Producto producto = buscar(id);
        // Comprobación EXPLÍCITA antes de borrar. No basta con esperar el error de la BD:
        // si el ingrediente está cargado en memoria, Hibernate falla antes de llegar a la
        // BD con otra excepción (TransientPropertyValueException) y acabaría en un 500.
        if (repository.seUsaEnRecetas(id)) {
            throw new ConflictoException("No se puede borrar '" + producto.getNombre()
                    + "': se usa en alguna receta. Quítalo antes de la receta.");
        }
        // Lo mismo con el historial de compras: un formato que está en un albarán no se borra.
        if (repository.seUsaEnAlbaranes(id)) {
            throw new ConflictoException("No se puede borrar '" + producto.getNombre()
                    + "': aparece en algún albarán, que es el historial de compras.");
        }
        // Decidido por Nahuel (2026-12-19): borrar un producto borra también sus formatos de
        // compra y los precios de esos formatos (antes había que ir de abajo arriba a mano).
        // Lo que NO se borra solo es una receta: eso sigue dando 409 (comprobado arriba).
        // Orden: precios -> formatos -> raciones -> producto, para no romper claves foráneas.
        precioRepository.deleteByArticuloProductoId(id);
        articuloRepository.deleteByProductoId(id);
        racionRepository.deleteByProductoId(id);
        try {
            repository.delete(producto);
            // flush() ejecuta el DELETE ya: si la BD lo rechaza por una clave foránea
            // (el producto está en una receta), el error salta AQUÍ y lo traducimos.
            repository.flush();
        } catch (DataIntegrityViolationException e) {
            // Red de seguridad por si alguien añade el producto a una receta justo entre
            // la comprobación y el DELETE. El rollback deshace también el borrado de raciones.
            throw new ConflictoException("No se puede borrar '" + producto.getNombre()
                    + "': está en uso. Vuelve a intentarlo.");
        }
    }

    private Producto buscar(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el producto con id " + id));
    }
}
