package com.barcostes.bar_costes.lectura;

/**
 * "Puerto" (port) para leer documentos con IA.
 *
 * El resto de la aplicación depende de esta INTERFAZ, no de Claude directamente
 * (principio de inversión de dependencias, la D de SOLID). Ventajas:
 *  - En los tests se sustituye por una implementación falsa: sin red y sin coste.
 *  - Cambiar de proveedor de IA solo afecta a la clase que la implementa (el "adaptador").
 */
public interface LectorDocumentos {

    /**
     * @param contenido bytes del archivo (imagen o PDF)
     * @param tipoMime  "image/jpeg", "image/png", "image/webp" o "application/pdf"
     * @param catalogo  texto con los proveedores y formatos existentes, para que la IA
     *                  reconozca lo que ya tenemos dado de alta
     */
    LecturaIa leer(byte[] contenido, String tipoMime, String catalogo);
}
