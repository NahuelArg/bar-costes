package com.barcostes.bar_costes.costes;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.UnidadMedida;

/** Lo último que se pagó por un producto: cuánto, a quién, cuándo y en qué formato. Con IVA. */
public record UltimoPrecioResponse(
        Integer idProducto,
        Integer idProveedor,
        String nombreProveedor,
        LocalDate fecha,
        BigDecimal importe,
        String formato,
        Integer unidadesPorFormato,
        BigDecimal contenidoPorUnidad,
        UnidadMedida unidadMedida,
        UnidadMedida unidadBase,
        BigDecimal costePorUnidadBaseConIva) {

    static UltimoPrecioResponse from(Precio p) {
        Articulo a = p.getArticulo();
        return new UltimoPrecioResponse(
                a.getProducto().getId(),
                p.getProveedor().getId(),
                p.getProveedor().getNombre(),
                p.getFecha(),
                CalculadoraCostes.paraMostrar(p.getImporte()),
                a.getFormato(),
                a.getUnidadesPorFormato(),
                a.getContenidoPorUnidad(),
                a.getUnidadMedida(),
                a.getUnidadMedida().unidadBase(),
                // El importe ya lleva IVA (es lo pagado), así que el coste sale con IVA.
                CalculadoraCostes.paraMostrar(CalculadoraCostes.costePorUnidadBase(
                        p.getImporte(), a.getUnidadesPorFormato(), a.getContenidoPorUnidad(), a.getUnidadMedida())));
    }
}
