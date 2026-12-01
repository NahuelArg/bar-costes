package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO de salida de un precio. Jackson serializa LocalDate como "2026-12-01" (ISO-8601)
 * y BigDecimal como número JSON sin pérdida de precisión.
 */
public record PrecioResponse(
        Integer id,
        Integer idArticulo,
        Integer idProveedor,
        String nombreProveedor,
        LocalDate fecha,
        BigDecimal importe) {

    public static PrecioResponse from(Precio precio) {
        return new PrecioResponse(
                precio.getId(),
                precio.getArticulo().getId(),
                precio.getProveedor().getId(),
                precio.getProveedor().getNombre(),
                precio.getFecha(),
                precio.getImporte());
    }
}
