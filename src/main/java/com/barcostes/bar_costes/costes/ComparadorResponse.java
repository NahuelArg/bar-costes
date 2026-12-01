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
            BigDecimal importe,
            // --- cálculo ---
            UnidadMedida unidadBase,          // KG, L o UNID: en qué se expresa el coste
            BigDecimal costePorUnidadBase,     // EUR por KG / L / UNID, sin IVA
            BigDecimal costePorUnidadBaseConIva,
            boolean masBarato) {               // el más barato de su misma unidad base
    }
}
