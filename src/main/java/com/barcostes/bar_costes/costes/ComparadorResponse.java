package com.barcostes.bar_costes.costes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

/**
 * Respuesta de GET /api/productos/{id}/comparador.
 *
 * Records anidados (nested records): FilaComparador solo tiene sentido dentro de
 * esta respuesta, así que la declaramos aquí dentro. En JSON queda:
 *
 * {
 *   "idProducto": 18, "nombreProducto": "Cerveza", "ivaPorcentaje": 21.00,
 *   "fechaReferencia": "2026-12-01",
 *   "filas": [ { "idArticulo": 1, ..., "costePorUnidadBase": 2.34, "masBarato": true } ]
 * }
 */
public record ComparadorResponse(
        Integer idProducto,
        String nombreProducto,
        BigDecimal ivaPorcentaje,
        BigDecimal mermaPorcentaje, // merma estimada del producto (0 si no se ha configurado)
        BigDecimal unidadesPorKilo, // "de 1 kg salen 25"; null si no se gasta por unidades
        LocalDate fechaReferencia, // el "hoy" usado para elegir los precios vigentes
        List<FilaComparador> filas) {

    /**
     * Una fila = un articulo del producto en un proveedor, con su precio vigente.
     * Los importes y costes se muestran con 2 decimales (CalculadoraCostes.paraMostrar).
     */
    public record FilaComparador(
            // --- articulo ---
            Integer idArticulo,
            String formato,
            Integer unidadesPorFormato,
            BigDecimal contenidoPorUnidad,
            UnidadMedida unidadMedida,
            // --- proveedor ---
            Integer idProveedor,
            String nombreProveedor,
            // --- precio vigente ---
            LocalDate fechaPrecio,
            BigDecimal importe,                // lo pagado por el formato, IVA incluido
            // --- cálculo ---
            UnidadMedida unidadBase,          // KG, L o UNID: en qué se expresa el coste
            BigDecimal costePorUnidadBase,     // EUR por KG / L / UNID, sin IVA
            BigDecimal costePorUnidadBaseConIva,
            BigDecimal costePorUnidadSueltaConIva, // 8 EUR/KG y 25 por kilo -> 0.32; null si no aplica
            boolean masBarato,                 // el más barato de su misma unidad base
            // --- rendimiento ---
            BigDecimal cantidadFormato,        // contenido total en unidad base (barril: 50 L)
            BigDecimal cantidadMermada,        // lo que se pierde por la merma (8 % de 50 L: 4 L)
            List<RacionCalculada> raciones) {  // vacía si el producto no tiene raciones de esa unidad
    }

    /**
     * Rendimiento de una ración del producto en ESTE formato y proveedor.
     * Ejemplo: Caña 500 ML -> 92 por barril, 1.20 EUR cada una (1.45 con IVA).
     */
    public record RacionCalculada(
            String nombre,
            BigDecimal cantidad,
            UnidadMedida unidadMedida,
            long racionesPorFormato,
            BigDecimal costePorRacion,
            BigDecimal costePorRacionConIva) {
    }
}
