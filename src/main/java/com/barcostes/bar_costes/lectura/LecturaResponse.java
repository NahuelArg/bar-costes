package com.barcostes.bar_costes.lectura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.barcostes.bar_costes.catalogo.CategoriaProducto;
import com.barcostes.bar_costes.catalogo.UnidadMedida;

/**
 * POST /api/lecturas -> lo leído del documento, YA VALIDADO, listo para que una persona
 * lo revise. No se guarda nada todavía: eso lo hace POST /api/lecturas/confirmar.
 * Los campos que la IA no ha podido determinar van a null.
 */
public record LecturaResponse(
        String proveedorLeido,
        Integer idProveedor,          // proveedor existente reconocido, o null
        LocalDate fecha,              // null si no aparece o no se ha podido leer
        String numeroDocumento,       // nº de factura, albarán o ticket; null si no aparece
        List<LineaLeida> lineas) {

    public record LineaLeida(
            String descripcion,           // texto original del documento
            Integer idArticulo,           // formato existente reconocido, o null
            Integer idProducto,           // producto existente reconocido, o null
            String nombreProducto,        // sugerido por la IA (para crear uno nuevo)
            CategoriaProducto categoria,  // sugerida por la IA (para crear uno nuevo)
            String envase,
            int unidadesPorFormato,
            BigDecimal contenidoPorUnidad, // null si no se sabe
            UnidadMedida unidadMedida,     // null si no se sabe
            BigDecimal precioSinIva,
            BigDecimal ivaPorcentaje,
            Integer idTipoIva,            // tipo de IVA del catálogo que corresponde, o null
            BigDecimal importeConIva,     // lo que se apuntará: precio sin IVA + IVA
            String dudas,
            BigDecimal cantidad) {        // formatos comprados (o kilos, si va al peso); null si no se sabe
    }
}
