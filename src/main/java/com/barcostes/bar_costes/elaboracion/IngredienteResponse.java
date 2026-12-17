package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

public record IngredienteResponse(Integer id, Integer idProducto, String nombreProducto,
                                  BigDecimal cantidad, UnidadMedida unidadMedida,
                                  BigDecimal mermaPorcentaje) {   // la propia de la receta; null = la del producto

    public static IngredienteResponse from(Ingrediente i) {
        return new IngredienteResponse(i.getId(), i.getProducto().getId(), i.getProducto().getNombre(),
                i.getCantidad(), i.getUnidadMedida(), i.getMermaPorcentaje());
    }
}
