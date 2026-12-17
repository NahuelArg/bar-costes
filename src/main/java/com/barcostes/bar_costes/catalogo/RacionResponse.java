package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

public record RacionResponse(Integer id, String nombre, BigDecimal cantidad, UnidadMedida unidadMedida) {

    public static RacionResponse from(Racion r) {
        return new RacionResponse(r.getId(), r.getNombre(), r.getCantidad(), r.getUnidadMedida());
    }
}
