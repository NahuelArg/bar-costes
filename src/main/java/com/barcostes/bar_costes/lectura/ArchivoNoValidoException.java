package com.barcostes.bar_costes.lectura;

/** Archivo vacío, de un tipo no admitido o demasiado grande. Se traduce a 400. */
public class ArchivoNoValidoException extends RuntimeException {

    public ArchivoNoValidoException(String mensaje) {
        super(mensaje);
    }
}
