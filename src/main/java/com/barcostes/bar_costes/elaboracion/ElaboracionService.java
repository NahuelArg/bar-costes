package com.barcostes.bar_costes.elaboracion;

import java.util.Comparator;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.catalogo.Producto;
import com.barcostes.bar_costes.catalogo.ProductoRepository;
import com.barcostes.bar_costes.catalogo.TipoIva;
import com.barcostes.bar_costes.catalogo.TipoIvaRepository;
import com.barcostes.bar_costes.comun.ConflictoException;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;

/** Altas, cambios y bajas de elaboraciones e ingredientes. El cálculo está en EscandalloService. */
@Service
public class ElaboracionService {

    private final ElaboracionRepository repository;
    private final IngredienteRepository ingredienteRepository;
    private final ProductoRepository productoRepository;
    private final TipoIvaRepository tipoIvaRepository;

    public ElaboracionService(ElaboracionRepository repository, IngredienteRepository ingredienteRepository,
                              ProductoRepository productoRepository, TipoIvaRepository tipoIvaRepository) {
        this.repository = repository;
        this.ingredienteRepository = ingredienteRepository;
        this.productoRepository = productoRepository;
        this.tipoIvaRepository = tipoIvaRepository;
    }

    @Transactional(readOnly = true)
    public List<ElaboracionResponse> listar() {
        return repository.findAll().stream()
                .map(ElaboracionResponse::from)
                .sorted(Comparator.comparing(ElaboracionResponse::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    @Transactional
    public ElaboracionResponse crear(ElaboracionRequest r) {
        String nombre = r.nombre().trim();
        if (repository.existsByNombreIgnoreCase(nombre)) {
            throw new ConflictoException("Ya existe una elaboración llamada '" + nombre + "'");
        }
        Elaboracion e = new Elaboracion(nombre, tipoIva(r.idTipoIvaVenta()), r.precioVenta(), r.foodCostObjetivo(),
                r.racionesPorLote());
        return ElaboracionResponse.from(guardar(e, nombre));
    }

    @Transactional
    public ElaboracionResponse actualizar(Integer id, ElaboracionRequest r) {
        Elaboracion e = buscar(id);
        String nombre = r.nombre().trim();
        if (repository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new ConflictoException("Ya existe otra elaboración llamada '" + nombre + "'");
        }
        e.actualizar(nombre, tipoIva(r.idTipoIvaVenta()), r.precioVenta(), r.foodCostObjetivo(), r.racionesPorLote());
        return ElaboracionResponse.from(guardar(e, nombre));
    }

    @Transactional
    public IngredienteResponse anadirIngrediente(Integer idElaboracion, IngredienteRequest r) {
        Elaboracion e = buscar(idElaboracion);
        Producto producto = productoRepository.findById(r.idProducto())
                .orElseThrow(() -> new ReferenciaInvalidaException("idProducto",
                        "No existe el producto con id " + r.idProducto()));
        String mensaje = "'" + producto.getNombre() + "' ya está en la receta: borra la línea y vuelve a añadirla con la cantidad total";
        if (ingredienteRepository.existsByElaboracionIdAndProductoId(idElaboracion, producto.getId())) {
            throw new ConflictoException(mensaje);
        }
        producto.adoptarUnidad(r.unidadMedida(), "unidadMedida");
        try {
            Ingrediente i = ingredienteRepository.saveAndFlush(
                    new Ingrediente(e, producto, r.cantidad(), r.unidadMedida(), r.mermaPorcentaje()));
            return IngredienteResponse.from(i);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictoException(mensaje);
        }
    }

    @Transactional
    public void borrarIngrediente(Integer idElaboracion, Integer idIngrediente) {
        // Comprobamos que la línea es de ESA elaboración (evita IDOR, como en las raciones).
        Ingrediente i = ingredienteRepository.findById(idIngrediente)
                .filter(x -> x.getElaboracion().getId().equals(idElaboracion))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe el ingrediente " + idIngrediente + " en la elaboración " + idElaboracion));
        ingredienteRepository.delete(i);
        Producto producto = i.getProducto();
        producto.liberarUnidad(productoRepository.contarUsos(producto.getId()));
    }

    @Transactional(readOnly = true)
    public ElaboracionResponse obtener(Integer id) {
        return ElaboracionResponse.from(buscar(id));
    }

    /**
     * Los ingredientes se borran en la BD por ON DELETE CASCADE. Pero Hibernate no lo
     * sabe: si alguno estuviera cargado en memoria, quedaría "huérfano" en la sesión.
     * Por claridad los borramos explícitamente antes, en la misma transacción.
     */
    @Transactional
    public void borrar(Integer id) {
        Elaboracion e = buscar(id);
        List<Ingrediente> ingredientes = ingredienteRepository.findByElaboracionIdOrderByIdAsc(id);
        ingredienteRepository.deleteAll(ingredientes);
        repository.delete(e);
        // Un producto que solo se usaba en esta receta queda con la unidad libre.
        ingredientes.forEach(i -> i.getProducto()
                .liberarUnidad(productoRepository.contarUsos(i.getProducto().getId())));
    }

    Elaboracion buscar(Integer id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la elaboración con id " + id));
    }

    private TipoIva tipoIva(Integer id) {
        return tipoIvaRepository.findById(id)
                .orElseThrow(() -> new ReferenciaInvalidaException("idTipoIvaVenta", "No existe el tipo de IVA con id " + id));
    }

    /** saveAndFlush + traducción del UNIQUE(nombre) a 409 si dos peticiones chocan a la vez. */
    private Elaboracion guardar(Elaboracion e, String nombre) {
        try {
            return repository.saveAndFlush(e);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictoException("Ya existe una elaboración llamada '" + nombre + "'");
        }
    }
}
