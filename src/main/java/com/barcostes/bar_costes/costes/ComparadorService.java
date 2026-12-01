package com.barcostes.bar_costes.costes;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.PrecioRepository;
import com.barcostes.bar_costes.catalogo.Producto;
import com.barcostes.bar_costes.catalogo.ProductoRepository;
import com.barcostes.bar_costes.catalogo.UnidadMedida;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.costes.ComparadorResponse.FilaComparador;

/**
 * Orquesta el comparador: carga datos, delega los cálculos en CalculadoraCostes
 * y monta la respuesta. La lógica numérica NO está aquí (está en la calculadora,
 * probada con tests unitarios); este servicio solo coordina (orchestration).
 */
@Service
public class ComparadorService {

    private final ProductoRepository productoRepository;
    private final PrecioRepository precioRepository;
    private final Clock clock;

    public ComparadorService(ProductoRepository productoRepository,
                             PrecioRepository precioRepository,
                             Clock clock) {
        this.productoRepository = productoRepository;
        this.precioRepository = precioRepository;
        this.clock = clock;
    }

    /** Clave de agrupación: un par (articulo, proveedor). Un record da equals/hashCode gratis. */
    private record Par(Integer idArticulo, Integer idProveedor) {
    }

    /** Resultado intermedio con los valores a 4 decimales, antes de redondear para mostrar. */
    private record Calculo(Precio precio, BigDecimal coste, BigDecimal costeConIva) {
        UnidadMedida unidadBase() {
            return precio.getArticulo().getUnidadMedida().unidadBase();
        }
    }

    @Transactional(readOnly = true)
    public ComparadorResponse comparar(Integer idProducto) {
        Producto producto = productoRepository.findById(idProducto)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el producto con id " + idProducto));
        BigDecimal iva = producto.getTipoIva().getPorcentaje();

        // "Hoy" según el Clock inyectado (zona horaria configurada; fijo en los tests).
        LocalDate hoy = LocalDate.now(clock);

        // 1) Una sola consulta: todo el historial del producto con fecha <= hoy.
        List<Precio> historial = precioRepository.findHistorialDeProductoHasta(idProducto, hoy);

        // 2) Agrupar por par (articulo, proveedor) y quedarnos con el precio vigente de cada uno.
        //    groupingBy crea un Map<Par, List<Precio>>: cada lista es el historial de un par.
        Map<Par, List<Precio>> historialPorPar = historial.stream()
                .collect(Collectors.groupingBy(
                        p -> new Par(p.getArticulo().getId(), p.getProveedor().getId())));

        // 3) Calcular el coste de cada precio vigente (a 4 decimales).
        //    Optional::stream convierte "vacío" en "ningún elemento": descarta pares sin precio.
        List<Calculo> calculos = historialPorPar.values().stream()
                .map(h -> CalculadoraCostes.precioVigente(h, hoy))
                .flatMap(Optional::stream)
                .map(p -> calcular(p, iva))
                .toList();

        // 4) Mínimo por unidad base. Solo se comparan costes de la misma unidad:
        //    3 EUR/KG y 2 EUR/UNID no son comparables entre sí.
        Map<UnidadMedida, BigDecimal> minimoPorUnidad = calculos.stream()
                .collect(Collectors.toMap(
                        Calculo::unidadBase,
                        Calculo::coste,
                        BinaryOperator.minBy(Comparator.naturalOrder())));

        // 5) Construir las filas, ordenadas por unidad base y de más barato a más caro.
        List<FilaComparador> filas = calculos.stream()
                .sorted(Comparator.comparing(Calculo::unidadBase).thenComparing(Calculo::coste))
                .map(c -> aFila(c, minimoPorUnidad.get(c.unidadBase())))
                .toList();

        return new ComparadorResponse(producto.getId(), producto.getNombre(), iva, hoy, filas);
    }

    private static Calculo calcular(Precio precio, BigDecimal iva) {
        Articulo a = precio.getArticulo();
        return new Calculo(
                precio,
                CalculadoraCostes.costePorUnidadBase(
                        precio.getImporte(), a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida()),
                CalculadoraCostes.costePorUnidadBaseConIva(
                        precio.getImporte(), a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida(), iva));
    }

    private static FilaComparador aFila(Calculo c, BigDecimal minimo) {
        Precio p = c.precio();
        Articulo a = p.getArticulo();
        return new FilaComparador(
                a.getId(),
                a.getFormato(),
                a.getUnidadesPorFormato(),
                a.getContenidoPorUnidad(),
                a.getUnidadMedida(),
                p.getProveedor().getId(),
                p.getProveedor().getNombre(),
                p.getFecha(),
                CalculadoraCostes.paraMostrar(p.getImporte()),
                c.unidadBase(),
                CalculadoraCostes.paraMostrar(c.coste()),
                CalculadoraCostes.paraMostrar(c.costeConIva()),
                // Se compara con el valor a 4 decimales, no con el mostrado.
                // compareTo y NO equals: para BigDecimal, 2.5 y 2.50 NO son "equals"
                // (distinta escala) pero compareTo devuelve 0. Si hay empate, todos son "más barato".
                c.coste().compareTo(minimo) == 0);
    }
}
