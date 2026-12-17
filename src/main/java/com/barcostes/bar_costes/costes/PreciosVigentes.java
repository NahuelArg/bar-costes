package com.barcostes.bar_costes.costes;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.PrecioRepository;

/**
 * Precios vigentes de un producto: para cada par (articulo, proveedor), el de fecha
 * más reciente con fecha <= hoy.
 *
 * Se extrajo de ComparadorService cuando el escandallo necesitó lo mismo
 * (refactor "Extract Class"): una regla de negocio, un único sitio. Si mañana cambia
 * la definición de "vigente", se cambia aquí y la heredan comparador y escandallo.
 *
 * @Component: bean de Spring sin un rol concreto (no es @Service ni @Repository);
 * se inyecta en los servicios que lo necesitan.
 */
@Component
public class PreciosVigentes {

    private final PrecioRepository precioRepository;

    public PreciosVigentes(PrecioRepository precioRepository) {
        this.precioRepository = precioRepository;
    }

    /** Clave de agrupación: un par (articulo, proveedor). Un record da equals/hashCode gratis. */
    private record Par(Integer idArticulo, Integer idProveedor) {
    }

    /**
     * Debe llamarse dentro de una transacción (la del servicio que lo usa): los Precio
     * devueltos traen articulo y proveedor cargados con join fetch.
     */
    public List<Precio> de(Integer idProducto, LocalDate hoy) {
        // 1) Una sola consulta: todo el historial del producto con fecha <= hoy.
        List<Precio> historial = precioRepository.findHistorialDeProductoHasta(idProducto, hoy);

        // 2) Agrupar por par (articulo, proveedor): cada lista es el historial de un par.
        Map<Par, List<Precio>> historialPorPar = historial.stream()
                .collect(Collectors.groupingBy(
                        p -> new Par(p.getArticulo().getId(), p.getProveedor().getId())));

        // 3) El vigente de cada par. Optional::stream descarta los pares sin precio vigente.
        return historialPorPar.values().stream()
                .map(h -> CalculadoraCostes.precioVigente(h, hoy))
                .flatMap(Optional::stream)
                .toList();
    }
}
