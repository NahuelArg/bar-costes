package com.barcostes.bar_costes.lectura;

/**
 * El documento se recibió bien pero no se ha podido leer (foto ilegible, no es una
 * factura...). Se traduce a 422 Unprocessable Content: la petición es correcta,
 * pero su contenido no se puede procesar.
 */
public class LecturaFallidaException extends RuntimeException {

    public LecturaFallidaException(String mensaje) {
        super(mensaje);
    }
}
