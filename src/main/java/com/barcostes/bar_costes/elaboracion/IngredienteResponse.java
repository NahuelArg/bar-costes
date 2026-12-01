package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

public record IngredienteResponse(Integer id, Integer idProducto, String nombreProducto,
                                  BigDecimal cantidad, UnidadMedida unidadMedida) {

    public static IngredienteResponse from(Ingrediente i) {
        return new IngredienteResponse(i.getId(), i.getProducto().getId(), i.getProducto().getNombre(),
                i.getCantidad(), i.getUnidadMedida());
    }
}
