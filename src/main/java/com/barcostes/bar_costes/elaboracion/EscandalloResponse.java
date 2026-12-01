package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

/**
 * GET /api/elaboraciones/{id}/escandallo
 *
 * TODO CON IVA: los importes apuntados ya incluyen el IVA de compra y el precio de carta
 * incluye el de venta. Así todas las cifras cuadran a simple vista (margen = carta - coste),
 * que es lo que se ha pedido para que la app sea fácil de entender.
 * Los campos que no se pueden calcular van a null (p. ej. margen si no hay precio de carta).
 * Importante: si "completo" es false, a algún ingrediente le falta precio y el coste
 * total (y todo lo que se deriva de él) se queda CORTO.
 */
public record EscandalloResponse(
        Integer id,
        String nombre,
        BigDecimal ivaVentaPorcentaje,      // informativo: ya no interviene en los cálculos
        LocalDate fechaReferencia,
        List<LineaEscandallo> ingredientes,
        BigDecimal costeTotal,              // coste de ingredientes, IVA incluido
        boolean completo,
        // --- precio sugerido ---
        BigDecimal foodCostObjetivo,        // % del precio de carta que se quiere gastar en ingredientes
        BigDecimal precioSugerido,          // precio de carta (IVA incluido) para cumplir el objetivo
        // --- con el precio actual ---
        BigDecimal precioVenta,             // en carta, IVA incluido
        BigDecimal margen,                  // precioVenta - costeTotal
        BigDecimal foodCost) {              // % del precio de carta que se va en ingredientes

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
            BigDecimal costePorUnidadBase,  // del formato más barato, con IVA, sin merma
            BigDecimal coste) {             // de la cantidad usada, con IVA y merma
    }
}
