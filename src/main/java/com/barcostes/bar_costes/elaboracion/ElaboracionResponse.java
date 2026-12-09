package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

public record ElaboracionResponse(
        Integer id,
        String nombre,
        Integer idTipoIvaVenta,
        BigDecimal ivaVentaPorcentaje,
        BigDecimal precioVenta,
        BigDecimal foodCostObjetivo,
        BigDecimal racionesPorLote) {

    public static ElaboracionResponse from(Elaboracion e) {
        return new ElaboracionResponse(
                e.getId(), e.getNombre(),
                e.getTipoIvaVenta().getId(), e.getTipoIvaVenta().getPorcentaje(),
                e.getPrecioVenta(), e.getFoodCostObjetivo(), e.getRacionesPorLote());
    }
}
