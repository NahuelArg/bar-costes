package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

/**
 * GET /api/elaboraciones/{id}/escandallo
 *
 * Todos los importes SIN IVA salvo los que dicen "ConIva" y precioVenta (precio de carta).
 * Los campos que no se pueden calcular van a null (p. ej. margen si no hay precio de venta).
 * Importante: si "completo" es false, a algún ingrediente le falta precio y el coste
 * total (y todo lo que se deriva de él) se queda CORTO.
 */
public record EscandalloResponse(
        Integer id,
        String nombre,
        BigDecimal ivaVentaPorcentaje,
        LocalDate fechaReferencia,
        List<LineaEscandallo> ingredientes,
        BigDecimal costeTotal,
        boolean completo,
        // --- precio sugerido ---
        BigDecimal foodCostObjetivo,
        BigDecimal precioSugerido,          // sin IVA
        BigDecimal precioSugeridoConIva,    // el que pondrías en carta
        // --- con el precio actual ---
        BigDecimal precioVenta,             // en carta, IVA incluido
        BigDecimal precioVentaSinIva,
        BigDecimal margen,                  // precioVentaSinIva - costeTotal
        BigDecimal foodCost) {              // % del precio sin IVA que se va en ingredientes

    /**
     * Una línea por ingrediente, con el proveedor y formato más baratos que se han usado.
     * Si el ingrediente no tiene precio vigente en esa unidad, tienePrecio = false y los
     * campos del precio van a null.
     */
    public record LineaEscandallo(
            Integer idIngrediente,
            Integer idProducto,
            String nombreProducto,
            BigDecimal cantidad,
            UnidadMedida unidadMedida,
            BigDecimal mermaPorcentaje,
            boolean tienePrecio,
            String nombreProveedor,
            String formato,
            Integer unidadesPorFormato,
            BigDecimal contenidoPorUnidad,
            UnidadMedida unidadMedidaFormato,
            UnidadMedida unidadBase,
            BigDecimal costePorUnidadBase,  // del formato más barato, sin merma
            BigDecimal coste) {             // de la cantidad usada, con merma
    }
}
