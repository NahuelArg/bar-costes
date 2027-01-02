package com.barcostes.bar_costes.costes;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.Producto;
import com.barcostes.bar_costes.catalogo.ProductoRepository;
import com.barcostes.bar_costes.catalogo.Racion;
import com.barcostes.bar_costes.catalogo.RacionRepository;
import com.barcostes.bar_costes.catalogo.UnidadMedida;
import com.barcostes.bar_costes.comun.RecursoNoEncontradoException;
import com.barcostes.bar_costes.costes.ComparadorResponse.FilaComparador;
import com.barcostes.bar_costes.costes.ComparadorResponse.RacionCalculada;

/**
 * Orquesta el comparador: carga datos, delega los cálculos en CalculadoraCostes
 * y monta la respuesta. La lógica numérica NO está aquí (está en la calculadora,
 * probada con tests unitarios); este servicio solo coordina (orchestration).
 */
@Service
public class ComparadorService {

    private final ProductoRepository productoRepository;
    private final PreciosVigentes preciosVigentes;
    private final RacionRepository racionRepository;
    private final Clock clock;

    public ComparadorService(ProductoRepository productoRepository,
                             PreciosVigentes preciosVigentes,
                             RacionRepository racionRepository,
                             Clock clock) {
        this.productoRepository = productoRepository;
        this.preciosVigentes = preciosVigentes;
        this.racionRepository = racionRepository;
        this.clock = clock;
    }

    /**
     * Datos del producto que se aplican a todas las filas. Agruparlos en un record
     * evita métodos con muchos parámetros sueltos (parameter object).
     */
    private record Contexto(Producto producto, BigDecimal iva, BigDecimal merma, List<Racion> raciones) {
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
        BigDecimal merma = producto.getMermaPorcentaje();
        Contexto contexto = new Contexto(producto, iva, merma, racionRepository.findByProductoIdOrderByCantidadDesc(idProducto));

        // "Hoy" según el Clock inyectado (zona horaria configurada; fijo en los tests).
        LocalDate hoy = LocalDate.now(clock);

        // 1-3) Precio vigente de cada par (articulo, proveedor) y su coste (a 4 decimales).
        List<Calculo> calculos = preciosVigentes.de(idProducto, hoy).stream()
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
                .map(c -> aFila(c, minimoPorUnidad.get(c.unidadBase()), contexto))
                .toList();

        return new ComparadorResponse(producto.getId(), producto.getNombre(), iva, merma,
                producto.getUnidadesPorKilo().orElse(null), hoy, filas);
    }

    /**
     * El importe apuntado es lo PAGADO, con IVA incluido. Por eso:
     *  - coste con IVA = importe / cantidad (directo)
     *  - coste sin IVA = (importe sin IVA) / cantidad
     * El ranking de "más barato" no cambia usando uno u otro: todas las filas son del
     * mismo producto y por tanto llevan el mismo IVA.
     */
    private static Calculo calcular(Precio precio, BigDecimal iva) {
        Articulo a = precio.getArticulo();
        BigDecimal sinIva = CalculadoraCostes.quitarIva(precio.getImporte(), iva);
        return new Calculo(
                precio,
                CalculadoraCostes.costePorUnidadBase(
                        sinIva, a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida()),
                CalculadoraCostes.costePorUnidadBase(
                        precio.getImporte(), a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida()));
    }

    private static FilaComparador aFila(Calculo c, BigDecimal minimo, Contexto ctx) {
        Precio p = c.precio();
        Articulo a = p.getArticulo();
        BigDecimal cantidad = CalculadoraCostes.cantidadEnUnidadBase(
                a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida());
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
                costePorUnidadSuelta(p, cantidad, ctx.producto()),
                // Se compara con el valor a 4 decimales, no con el mostrado.
                // compareTo y NO equals: para BigDecimal, 2.5 y 2.50 NO son "equals"
                // (distinta escala) pero compareTo devuelve 0. Si hay empate, todos son "más barato".
                c.coste().compareTo(minimo) == 0,
                cantidad,
                CalculadoraCostes.cantidadMermada(cantidad, ctx.merma()).setScale(3, CalculadoraCostes.REDONDEO),
                racionesDe(p, cantidad, c.unidadBase(), ctx));
    }

    /** Lo que cuesta cada unidad de un producto al peso (sin merma); null si no se gasta por unidades. */
    private static BigDecimal costePorUnidadSuelta(Precio p, BigDecimal cantidad, Producto producto) {
        if (producto.getUnidadesPorKilo().isEmpty()) {
            return null;
        }
        return producto.factorDeGasto(p.getArticulo().getUnidadMedida(), UnidadMedida.UNID)
                .map(porKilo -> p.getImporte().divide(
                        cantidad.multiply(porKilo), CalculadoraCostes.ESCALA_VISUAL, CalculadoraCostes.REDONDEO))
                .orElse(null);
    }

    /**
     * Rendimiento de cada ración del producto en este formato. Solo las raciones de
     * la misma unidad base (una "Caña" en ML no tiene sentido en un formato en UNID) o,
     * si se sabe cuántas salen de 1 kg, las raciones en unidades de un producto al peso.
     */
    private static List<RacionCalculada> racionesDe(Precio p, BigDecimal cantidad, UnidadMedida unidadBase,
                                                    Contexto ctx) {
        BigDecimal importeConIva = p.getImporte(); // lo apuntado ya incluye el IVA
        BigDecimal importeSinIva = CalculadoraCostes.quitarIva(importeConIva, ctx.iva());
        return ctx.raciones().stream()
                .filter(r -> ctx.producto().factorDeGasto(unidadBase, r.getUnidadMedida()).isPresent())
                .map(r -> {
                    BigDecimal racion = r.cantidadEnUnidadBase();
                    // El formato en la unidad de la ración: 5 kg -> 125 tiras, o 5 kg si va en gramos.
                    BigDecimal enSuUnidad = cantidad.multiply(
                            ctx.producto().factorDeGasto(unidadBase, r.getUnidadMedida()).orElseThrow());
                    BigDecimal util = CalculadoraCostes.cantidadUtil(enSuUnidad, ctx.merma());
                    return new RacionCalculada(
                            r.getNombre(),
                            r.getCantidad(),
                            r.getUnidadMedida(),
                            CalculadoraCostes.racionesPorFormato(util, racion),
                            CalculadoraCostes.paraMostrar(
                                    CalculadoraCostes.costePorRacion(importeSinIva, enSuUnidad, racion, ctx.merma())),
                            CalculadoraCostes.paraMostrar(
                                    CalculadoraCostes.costePorRacion(importeConIva, enSuUnidad, racion, ctx.merma())));
                })
                .toList();
    }
}
