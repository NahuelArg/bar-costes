package com.barcostes.bar_costes.lectura;

import java.util.List;

/**
 * Lo que devuelve la IA al leer un ticket o factura. Es la forma EXACTA del esquema
 * JSON de salida estructurada (ver EsquemaLectura): la IA no puede devolver otra cosa.
 *
 * Usamos valores "centinela" en lugar de null (-1 = "no hay coincidencia",
 * "" = "no se sabe", 0 = "no se sabe") porque así el esquema es más simple y estricto.
 * LecturaService los traduce a null y los valida antes de enseñarlos.
 */
public record LecturaIa(
        String proveedor,
        int idProveedorCoincidente,
        String fecha,
        String numeroDocumento,
        List<LineaIa> lineas) {

    /** Documento sin número (p. ej. un ticket de caja). */
    public LecturaIa(String proveedor, int idProveedorCoincidente, String fecha, List<LineaIa> lineas) {
        this(proveedor, idProveedorCoincidente, fecha, "", lineas);
    }

    public record LineaIa(
            String descripcion,
            String envase,
            int unidadesPorFormato,
            double contenidoPorUnidad,
            String unidadMedida,
            double precioUnitarioSinIva,
            double ivaPorcentaje,
            int idArticuloCoincidente,
            int idProductoCoincidente,
            String nombreProductoSugerido,
            String categoria,
            String dudas,
            double cantidad) {

        /** Línea de un solo formato comprado. */
        public LineaIa(String descripcion, String envase, int unidadesPorFormato, double contenidoPorUnidad,
                       String unidadMedida, double precioUnitarioSinIva, double ivaPorcentaje,
                       int idArticuloCoincidente, int idProductoCoincidente, String nombreProductoSugerido,
                       String categoria, String dudas) {
            this(descripcion, envase, unidadesPorFormato, contenidoPorUnidad, unidadMedida, precioUnitarioSinIva,
                    ivaPorcentaje, idArticuloCoincidente, idProductoCoincidente, nombreProductoSugerido,
                    categoria, dudas, 1);
        }
    }
}
