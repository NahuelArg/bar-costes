package com.barcostes.bar_costes.costes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.UnidadMedida;

/**
 * Reglas de negocio del cálculo de costes, escritas como funciones puras (pure functions):
 * el resultado depende solo de los parámetros, sin base de datos, sin Spring y sin
 * leer la fecha del sistema. Ventajas:
 *  - Se prueban con tests unitarios (unit tests) rapidísimos, sin arrancar nada.
 *  - Son deterministas: mismos datos de entrada -> mismo resultado, siempre.
 *
 * Es una clase de utilidades (utility class): final + constructor privado + métodos
 * static, porque no tiene estado que guardar.
 *
 * Política de redondeo (rounding policy):
 *  - Cálculos internos y comparaciones: 4 decimales (ESCALA_INTERNA).
 *  - Lo que se muestra al usuario: 2 decimales (ESCALA_VISUAL).
 *  - Siempre RoundingMode.HALF_UP (el "redondeo escolar": 0.125 -> 0.13).
 *    Ojo: BigDecimal NO usa HALF_UP por defecto en todas partes; hay que indicarlo
 *    siempre de forma explícita, o divide() puede lanzar ArithmeticException con
 *    resultados periódicos (10 / 3 = 3.333...).
 */
public final class CalculadoraCostes {

    public static final int ESCALA_INTERNA = 4;
    public static final int ESCALA_VISUAL = 2;
    public static final RoundingMode REDONDEO = RoundingMode.HALF_UP;
    /** Decimales de los pasos intermedios que no son exactos (p. ej. quitar el IVA). */
    static final int ESCALA_INTERMEDIA = 10;

    private static final BigDecimal CIEN = new BigDecimal("100");

    private CalculadoraCostes() {
        // No se instancia: solo métodos estáticos.
    }

    /**
     * Cantidad total del formato expresada en la unidad base.
     * Ejemplo: caja de 24 x 330 ML -> 24 * 330 * 0.001 = 7.92 L.
     *
     * multiply() de BigDecimal es EXACTO (no redondea), así que aquí no perdemos precisión.
     */
    public static BigDecimal cantidadEnUnidadBase(int unidadesPorFormato, BigDecimal contenidoPorUnidad,
                                                  UnidadMedida unidad) {
        return BigDecimal.valueOf(unidadesPorFormato)
                .multiply(contenidoPorUnidad)
                .multiply(unidad.factorABase());
    }

    /**
     * Coste por unidad base = importe / (unidades_por_formato * contenido_en_unidad_base).
     *
     * Ejemplo del enunciado: caja de 8 bolsas de 1 KG a 24,00 EUR -> 24 / (8 * 1) = 3.0000 EUR/KG.
     *
     * Solo se redondea UNA vez, al final, en la división. Redondear pasos intermedios
     * acumularía errores (error de redondeo acumulado, compounding rounding error).
     * La base de datos garantiza unidades > 0 y contenido > 0, así que no hay división por cero.
     */
    public static BigDecimal costePorUnidadBase(BigDecimal importe, int unidadesPorFormato,
                                                BigDecimal contenidoPorUnidad, UnidadMedida unidad) {
        BigDecimal cantidad = cantidadEnUnidadBase(unidadesPorFormato, contenidoPorUnidad, unidad);
        return importe.divide(cantidad, ESCALA_INTERNA, REDONDEO);
    }

    /**
     * Coste por unidad base con IVA incluido. El IVA se calcula al vuelo con el
     * porcentaje del producto; no se guarda en la base de datos (es un dato derivado,
     * y guardarlo podría quedar desincronizado si cambia el IVA).
     *
     * Se aplica el IVA al importe ANTES de dividir, para redondear una sola vez:
     *   (importe * (1 + iva/100)) / cantidad
     * Ejemplo: 24 EUR, 8 KG, IVA 10 % -> 26.40 / 8 = 3.3000 EUR/KG.
     */
    public static BigDecimal costePorUnidadBaseConIva(BigDecimal importe, int unidadesPorFormato,
                                                      BigDecimal contenidoPorUnidad, UnidadMedida unidad,
                                                      BigDecimal porcentajeIva) {
        BigDecimal cantidad = cantidadEnUnidadBase(unidadesPorFormato, contenidoPorUnidad, unidad);
        return conIva(importe, porcentajeIva).divide(cantidad, ESCALA_INTERNA, REDONDEO);
    }

    /**
     * Quita el IVA a un importe que lo incluye: 133.10 con 21 % -> 110.
     *
     * Los importes que se apuntan en la app son lo PAGADO (IVA incluido, lo que pone el
     * ticket). Dividir por 1.21 no siempre da un número exacto, así que usamos 10
     * decimales intermedios (ESCALA_INTERMEDIA) y se redondea UNA vez al final del
     * cálculo que lo use: así no se arrastran errores de redondeo.
     */
    public static BigDecimal quitarIva(BigDecimal importeConIva, BigDecimal porcentajeIva) {
        BigDecimal factorIva = BigDecimal.ONE.add(porcentajeIva.divide(CIEN));
        return importeConIva.divide(factorIva, ESCALA_INTERMEDIA, REDONDEO);
    }

    /** Importe con IVA, EXACTO (sin redondear): 110 con 21 % -> 133.10. */
    public static BigDecimal conIva(BigDecimal importe, BigDecimal porcentajeIva) {
        BigDecimal factorIva = BigDecimal.ONE.add(porcentajeIva.divide(CIEN)); // 21 -> 1.21 (exacto)
        return importe.multiply(factorIva);
    }

    // ------------------------------------------------------------------
    // Raciones y merma
    // ------------------------------------------------------------------

    /**
     * Cantidad que realmente se vende tras la merma: cantidad * (1 - merma/100).
     * Ejemplo: barril de 50 L con 8 % de merma -> 46 L útiles.
     */
    public static BigDecimal cantidadUtil(BigDecimal cantidadBase, BigDecimal mermaPorcentaje) {
        return cantidadBase.multiply(BigDecimal.ONE.subtract(mermaPorcentaje.divide(CIEN)));
    }

    /** Cantidad que se pierde: 50 L con 8 % -> 4 L. */
    public static BigDecimal cantidadMermada(BigDecimal cantidadBase, BigDecimal mermaPorcentaje) {
        return cantidadBase.multiply(mermaPorcentaje.divide(CIEN));
    }

    /**
     * Raciones COMPLETAS que salen de una cantidad: 46 L / 0.35 L = 131.43 -> 131.
     * RoundingMode.DOWN trunca: medio zurito no se puede vender como zurito.
     * longValueExact() lanza excepción si el resultado no cabe en un long, en vez de
     * truncarlo en silencio como haría longValue().
     */
    public static long racionesPorFormato(BigDecimal cantidadUtil, BigDecimal racionBase) {
        return cantidadUtil.divide(racionBase, 0, RoundingMode.DOWN).longValueExact();
    }

    /**
     * Coste real de una ración = importe * ración / cantidad_útil.
     * Ejemplo: barril 110 EUR, 50 L, merma 8 %, caña 0.5 L -> 110 * 0.5 / 46 = 1.1957.
     *
     * Es proporcional (no importe / raciones_enteras): lo que sobra de un barril no se
     * tira, se sirve en otra medida (si de un barril salen cañas Y zuritos, el resto
     * de unas completa las otras). Pásale el importe con IVA (conIva) para el coste con IVA.
     * El backend impide merma >= 100, así que cantidad_útil nunca es 0.
     */
    public static BigDecimal costePorRacion(BigDecimal importe, BigDecimal cantidadBase,
                                            BigDecimal racionBase, BigDecimal mermaPorcentaje) {
        return importe.multiply(racionBase)
                .divide(cantidadUtil(cantidadBase, mermaPorcentaje), ESCALA_INTERNA, REDONDEO);
    }

    // ------------------------------------------------------------------
    // Precio de venta, margen y food cost (escandallo)
    // ------------------------------------------------------------------

    /** Precio sin IVA a partir del precio con IVA: 2.50 con 10 % -> 2.2727. */
    public static BigDecimal sinIva(BigDecimal precioConIva, BigDecimal porcentajeIva) {
        BigDecimal factorIva = BigDecimal.ONE.add(porcentajeIva.divide(CIEN));
        return precioConIva.divide(factorIva, ESCALA_INTERNA, REDONDEO);
    }

    /**
     * Precio de venta (SIN IVA) para que el coste sea el % objetivo del precio.
     * Food cost 30 % -> precio = coste / 0.30. El objetivo se valida > 0 en la API y en la BD.
     */
    public static BigDecimal precioVentaSugerido(BigDecimal coste, BigDecimal foodCostObjetivo) {
        return coste.multiply(CIEN).divide(foodCostObjetivo, ESCALA_INTERNA, REDONDEO);
    }

    /**
     * Food cost: qué % del precio de venta (sin IVA) se va en ingredientes.
     * En hostelería se suele buscar entre un 25 y un 35 %.
     * Devuelve null si el precio es 0: no hay % que calcular (y evitamos dividir por cero).
     */
    public static BigDecimal foodCost(BigDecimal coste, BigDecimal precioSinIva) {
        if (precioSinIva.signum() == 0) {
            return null;
        }
        return coste.multiply(CIEN).divide(precioSinIva, ESCALA_INTERNA, REDONDEO);
    }

    /**
     * Coste de UNA ración a partir del coste de la receta entera (el lote).
     * Tortilla de 4,80 EUR que da 8 pinchos -> 0,6000 EUR por pincho.
     * El rendimiento se valida > 0 en la API y en la BD, así que no hay división por cero.
     */
    public static BigDecimal costePorRacionDeLote(BigDecimal costeLote, BigDecimal racionesPorLote) {
        return costeLote.divide(racionesPorLote, ESCALA_INTERNA, REDONDEO);
    }

    /** Pasa un valor interno (4 decimales) al formato de presentación (2 decimales). */
    public static BigDecimal paraMostrar(BigDecimal valor) {
        return valor.setScale(ESCALA_VISUAL, REDONDEO);
    }

    /**
     * Precio vigente = el de fecha más reciente con fecha <= hoy.
     *
     * Recibe el historial de UN par (articulo, proveedor). Los precios con fecha
     * futura se ignoran (están programados, aún no aplican). Si no hay ninguno
     * aplicable, devuelve Optional.empty() en lugar de null: el tipo obliga a quien
     * llama a tratar el caso "sin precio".
     *
     * "hoy" es un parámetro y no LocalDate.now(): así el test decide qué día es.
     */
    public static Optional<Precio> precioVigente(List<Precio> historial, LocalDate hoy) {
        return historial.stream()
                .filter(p -> !p.getFecha().isAfter(hoy))      // fecha <= hoy
                .max(Comparator.comparing(Precio::getFecha)); // la más reciente
    }
}
