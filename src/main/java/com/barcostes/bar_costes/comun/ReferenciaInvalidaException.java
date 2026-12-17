package com.barcostes.bar_costes.comun;

/**
 * El cuerpo de la petición apunta a una entidad que no existe
 * (p. ej. un articulo con idProducto = 99). Es un error del cliente: se traduce a 400.
 */
public class ReferenciaInvalidaException extends RuntimeException {

    private final String campo;

    public ReferenciaInvalidaException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
