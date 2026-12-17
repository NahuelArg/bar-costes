package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

public record ProductoResponse(Integer id, String nombre, BigDecimal ivaPorcentaje, BigDecimal mermaPorcentaje,
                               CategoriaProducto categoria,
                               // KG, L o UNID; null si el producto aún no tiene artículos, raciones ni recetas
                               UnidadMedida unidadBase) {

        public static ProductoResponse from(Producto producto){
            return new ProductoResponse(
                    producto.getId(),
                    producto.getNombre(),
                    producto.getTipoIva().getPorcentaje(),
                    producto.getMermaPorcentaje(),
                    producto.getCategoria(),
                    producto.getUnidadBase().orElse(null)
            );
        }

}
