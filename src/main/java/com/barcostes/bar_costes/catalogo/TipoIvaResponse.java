package com.barcostes.bar_costes.catalogo;
import java.math.BigDecimal;

public record TipoIvaResponse(Integer id, BigDecimal porcentaje) {

    public  static TipoIvaResponse from(TipoIva entidad){
        return new TipoIvaResponse(entidad.getId(), entidad.getPorcentaje());
    }
}
