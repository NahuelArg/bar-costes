package com.barcostes.bar_costes.compras.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cuánto se ha comprado de cada producto, a quién, a qué precio y cuánto se ha gastado.
 * Función pura sobre las líneas del periodo: ni BD ni Spring. Todo con IVA incluido.
 *
 * Los precios medios son PONDERADOS (gastado / cantidad), no la media de los precios: 10 cajas
 * a 18 EUR y 1 a 29 EUR salen a 19 EUR por caja, no a 23,50.
 */
public record EstadisticasCompras(BigDecimal gastado, int numeroCompras, List<PorProducto> productos) {

    private static final int ESCALA = 4;

    /** @param precioMedio lo pagado por unidad base (por litro, por kilo...) */
    public record PorProducto(int idProducto, String nombre, String categoria, String unidadBase,
                              BigDecimal cantidad, BigDecimal gastado, BigDecimal precioMedio,
                              List<PorProveedor> compras) {
    }

    /**
     * Un formato comprado a un proveedor: "a quién y a qué precio".
     *
     * @param cantidad formatos comprados; los precios son de UN formato
     */
    public record PorProveedor(int idProveedor, String proveedor, LineaComprada.Formato formato,
                               BigDecimal cantidad, BigDecimal gastado,
                               BigDecimal precioMedio, BigDecimal precioMinimo, BigDecimal precioMaximo,
                               LocalDate ultimaCompra) {
    }

    /** La unidad forma parte de la clave: kilos y unidades del mismo producto no se pueden sumar. */
    private record ClaveProducto(int idProducto, String unidadBase) {
    }

    private record ClaveProveedor(int idProveedor, int idArticulo) {
    }

    /** Productos y proveedores salen de mayor a menor gasto. */
    public static EstadisticasCompras de(List<LineaComprada> lineas) {
        List<PorProducto> productos = agrupar(lineas, l -> new ClaveProducto(l.idProducto(), l.unidadBase())).stream()
                .map(EstadisticasCompras::porProducto)
                .sorted(Comparator.comparing(PorProducto::gastado).reversed().thenComparing(PorProducto::nombre))
                .toList();
        int compras = (int) lineas.stream().map(LineaComprada::idAlbaran).distinct().count();
        return new EstadisticasCompras(sumar(lineas, LineaComprada::importe), compras, productos);
    }

    private static PorProducto porProducto(List<LineaComprada> lineas) {
        LineaComprada una = lineas.getFirst();
        BigDecimal cantidad = sumar(lineas, LineaComprada::cantidadBase);
        BigDecimal gastado = sumar(lineas, LineaComprada::importe);
        List<PorProveedor> proveedores = agrupar(lineas,
                l -> new ClaveProveedor(l.idProveedor(), l.formato().idArticulo())).stream()
                .map(EstadisticasCompras::porProveedor)
                .sorted(Comparator.comparing(PorProveedor::gastado).reversed().thenComparing(PorProveedor::proveedor))
                .toList();
        return new PorProducto(una.idProducto(), una.producto(), una.categoria(), una.unidadBase(),
                cantidad, gastado, dividir(gastado, cantidad), proveedores);
    }

    private static PorProveedor porProveedor(List<LineaComprada> lineas) {
        LineaComprada una = lineas.getFirst();
        BigDecimal cantidad = sumar(lineas, LineaComprada::cantidad);
        BigDecimal gastado = sumar(lineas, LineaComprada::importe);
        List<BigDecimal> precios = lineas.stream().map(LineaComprada::precioFormato).sorted().toList();
        LocalDate ultima = lineas.stream().map(LineaComprada::fecha).max(Comparator.naturalOrder()).orElseThrow();
        return new PorProveedor(una.idProveedor(), una.proveedor(), una.formato(), cantidad, gastado,
                dividir(gastado, cantidad), precios.getFirst(), precios.getLast(), ultima);
    }

    private static <K> Collection<List<LineaComprada>> agrupar(List<LineaComprada> lineas,
                                                               Function<LineaComprada, K> clave) {
        return lineas.stream().collect(Collectors.groupingBy(clave, LinkedHashMap::new, Collectors.toList())).values();
    }

    private static BigDecimal sumar(List<LineaComprada> lineas, Function<LineaComprada, BigDecimal> valor) {
        return lineas.stream().map(valor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La cantidad nunca es 0: la BD y LineaAlbaran exigen que sea mayor. */
    private static BigDecimal dividir(BigDecimal importe, BigDecimal cantidad) {
        return importe.divide(cantidad, ESCALA, RoundingMode.HALF_UP);
    }
}
