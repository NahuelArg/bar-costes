package com.barcostes.bar_costes.compras.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Una línea de un albarán CONFIRMADO con los nombres del catálogo: la entrada de EstadisticasCompras.
 *
 * @param cantidad           formatos comprados (3 cajas)
 * @param contenidoFormato   lo que trae UN formato en unidad base (caja 24 x 330 ml -> 7,92)
 * @param unidadBase         KG, L, UNID o M
 * @param importe            total pagado en la línea, IVA incluido
 */
public record LineaComprada(int idAlbaran, LocalDate fecha,
                            int idProveedor, String proveedor,
                            int idProducto, String producto, String categoria,
                            Formato formato, BigDecimal contenidoFormato, String unidadBase,
                            BigDecimal cantidad, BigDecimal importe) {

    /** Cómo viene el producto: "Caja" de 24 x 330 ML. */
    public record Formato(int idArticulo, String envase, int unidades, BigDecimal contenido, String unidadMedida) {
    }

    /** Lo comprado en unidad base: 3 cajas de 7,92 L -> 23,76 L. */
    public BigDecimal cantidadBase() {
        return cantidad.multiply(contenidoFormato);
    }

    /** Lo pagado por UN formato, a 4 decimales (igual que LineaAlbaran.importePorFormato). */
    public BigDecimal precioFormato() {
        return importe.divide(cantidad, 4, java.math.RoundingMode.HALF_UP);
    }
}
