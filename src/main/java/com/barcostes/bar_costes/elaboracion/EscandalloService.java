package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.Producto;
import com.barcostes.bar_costes.catalogo.UnidadMedida;
import com.barcostes.bar_costes.costes.CalculadoraCostes;
import com.barcostes.bar_costes.costes.PreciosVigentes;
import com.barcostes.bar_costes.elaboracion.EscandalloResponse.LineaEscandallo;

/**
 * Calcula el escandallo: coste de cada ingrediente con el ÚLTIMO precio pagado,
 * coste de la receta, coste por ración, precio de venta sugerido y margen.
 *
 * Por qué el último pagado y no el más barato: el escandallo responde "¿cuánto me
 * cuesta HOY servir esto?", y lo que cuesta es lo que se acaba de pagar. El más barato
 * puede ser de un proveedor al que ya no se compra; para eso está el comparador.
 *
 * Reutiliza PreciosVigentes y CalculadoraCostes: el escandallo no "sabe" cómo se elige
 * un precio vigente ni cómo se aplica la merma; solo combina esas piezas.
 */
@Service
public class EscandalloService {

    private final ElaboracionService elaboracionService;
    private final IngredienteRepository ingredienteRepository;
    private final PreciosVigentes preciosVigentes;
    private final Clock clock;

    public EscandalloService(ElaboracionService elaboracionService, IngredienteRepository ingredienteRepository,
                             PreciosVigentes preciosVigentes, Clock clock) {
        this.elaboracionService = elaboracionService;
        this.ingredienteRepository = ingredienteRepository;
        this.preciosVigentes = preciosVigentes;
        this.clock = clock;
    }

    /** Coste (4 decimales) de una línea; vacío si el ingrediente no tiene precio. */
    private record Linea(Ingrediente ingrediente, Optional<Precio> precio, BigDecimal costePorUnidadBase,
                         BigDecimal coste) {
    }

    @Transactional(readOnly = true)
    public EscandalloResponse calcular(Integer idElaboracion) {
        Elaboracion e = elaboracionService.buscar(idElaboracion);
        LocalDate hoy = LocalDate.now(clock);

        List<Linea> lineas = ingredienteRepository.findByElaboracionIdOrderByIdAsc(idElaboracion).stream()
                .map(i -> calcularLinea(i, hoy))
                .toList();

        // Coste de la receta entera (el lote): suma a 4 decimales de las líneas con precio.
        BigDecimal costeLote = lineas.stream()
                .map(Linea::coste)
                .filter(c -> c != null)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        boolean completo = lineas.stream().allMatch(l -> l.precio().isPresent());
        // Lo que se vende es una ración: precio sugerido, margen y food cost van por ración.
        BigDecimal total = CalculadoraCostes.costePorRacionDeLote(costeLote, e.getRacionesPorLote());

        // Todo con IVA: el coste ya lo incluye (sale de lo pagado) y el precio de carta también.
        // Precio sugerido: solo si hay objetivo. Margen y % real: solo si hay precio de carta.
        BigDecimal objetivo = e.getFoodCostObjetivo();
        BigDecimal sugerido = objetivo == null ? null : CalculadoraCostes.precioVentaSugerido(total, objetivo);
        BigDecimal precioVenta = e.getPrecioVenta();
        BigDecimal margen = precioVenta == null ? null : precioVenta.subtract(total);
        BigDecimal foodCost = precioVenta == null ? null : CalculadoraCostes.foodCost(total, precioVenta);

        return new EscandalloResponse(
                e.getId(), e.getNombre(), e.getTipoIvaVenta().getPorcentaje(), hoy,
                lineas.stream().map(EscandalloService::aLinea).toList(),
                CalculadoraCostes.paraMostrar(total),
                e.getRacionesPorLote(),
                CalculadoraCostes.paraMostrar(costeLote),
                completo,
                objetivo,
                mostrar(sugerido),
                precioVenta,
                mostrar(margen),
                mostrar(foodCost));
    }

    /**
     * Elige, entre los precios vigentes del producto que se pueden relacionar con la unidad
     * del ingrediente (25 G -> KG; 6 UNID -> KG si se sabe cuántas salen de 1 kg), el ÚLTIMO pagado (fecha más reciente; a igual fecha, el
     * último apuntado), y aplica la merma del ingrediente en esta receta.
     */
    private Linea calcularLinea(Ingrediente i, LocalDate hoy) {
        Producto producto = i.getProducto();

        Optional<Precio> ultimoPagado = preciosVigentes.de(producto.getId(), hoy).stream()
                .filter(p -> factorDeGasto(i, p).isPresent())
                .max(Comparator.comparing(Precio::getFecha).thenComparing(Precio::getId));

        if (ultimoPagado.isEmpty()) {
            return new Linea(i, Optional.empty(), null, null);
        }
        Precio p = ultimoPagado.get();
        Articulo a = p.getArticulo();
        // El formato, en la unidad en que se gasta: bolsa de 1 kg -> 25 tiras (o 1 kg si va en gramos).
        BigDecimal cantidadFormato = CalculadoraCostes.cantidadEnUnidadBase(
                        a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida())
                .multiply(factorDeGasto(i, p).orElseThrow());
        // Mismo cálculo que una ración: importe * cantidad usada / cantidad útil del formato.
        // El importe es lo pagado (IVA incluido), así que el coste sale con IVA.
        BigDecimal coste = CalculadoraCostes.costePorRacion(
                p.getImporte(), cantidadFormato, i.cantidadEnUnidadBase(), i.mermaEfectiva());
        BigDecimal costePorUnidadBase = p.getImporte()
                .divide(cantidadFormato, CalculadoraCostes.ESCALA_INTERNA, CalculadoraCostes.REDONDEO);
        return new Linea(i, ultimoPagado, costePorUnidadBase, coste);
    }

    private static Optional<BigDecimal> factorDeGasto(Ingrediente i, Precio p) {
        return i.getProducto().factorDeGasto(p.getArticulo().getUnidadMedida(), i.getUnidadMedida());
    }

    private static LineaEscandallo aLinea(Linea l) {
        Ingrediente i = l.ingrediente();
        Producto pr = i.getProducto();
        Precio p = l.precio().orElse(null);
        Articulo a = p == null ? null : p.getArticulo();
        return new LineaEscandallo(
                i.getId(), pr.getId(), pr.getNombre(), i.getCantidad(), i.getUnidadMedida(),
                i.mermaEfectiva(),
                i.getMermaPorcentaje() != null,
                p != null,
                p == null ? null : p.getProveedor().getNombre(),
                a == null ? null : a.getFormato(),
                a == null ? null : a.getUnidadesPorFormato(),
                a == null ? null : a.getContenidoPorUnidad(),
                a == null ? null : a.getUnidadMedida(),
                i.getUnidadMedida().unidadBase(),
                mostrar(l.costePorUnidadBase()),
                mostrar(l.coste()));
    }

    private static BigDecimal mostrar(BigDecimal valor) {
        return valor == null ? null : CalculadoraCostes.paraMostrar(valor);
    }
}
