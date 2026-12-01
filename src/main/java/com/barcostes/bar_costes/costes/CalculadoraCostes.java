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
        BigDecimal factorIva = BigDecimal.ONE.add(porcentajeIva.divide(CIEN)); // 21 -> 1.21 (exacto)
        BigDecimal importeConIva = importe.multiply(factorIva);
        BigDecimal cantidad = cantidadEnUnidadBase(unidadesPorFormato, contenidoPorUnidad, unidad);
        return importeConIva.divide(cantidad, ESCALA_INTERNA, REDONDEO);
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
