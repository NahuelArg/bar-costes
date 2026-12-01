package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

public record ProductoResponse(Integer id, String nombre, BigDecimal ivaPorcentaje, BigDecimal mermaPorcentaje) {

        public static ProductoResponse from(Producto producto){
            return new ProductoResponse(
                    producto.getId(),
                    producto.getNombre(),
                    producto.getTipoIva().getPorcentaje(),
                    producto.getMermaPorcentaje()
            );
        }

}
