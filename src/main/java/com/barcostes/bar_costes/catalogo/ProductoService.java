package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    // Inyección de dependencias por constructor (constructor injection): Spring pasa
    // los repositorios al crear el servicio. Es la forma recomendada frente a
    // @Autowired en atributos: los campos pueden ser final y el test es trivial.
    public ProductoService(ProductoRepository repository, TipoIvaRepository tipoIvaRepository) {
        this.repository = repository;
        this.tipoIvaRepository = tipoIvaRepository;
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
        Producto producto = repository.save(new Producto(request.nombre().trim(), tipoIva));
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
}
