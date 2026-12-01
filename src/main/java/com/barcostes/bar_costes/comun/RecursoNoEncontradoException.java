package com.barcostes.bar_costes.comun;

/**
 * El recurso pedido en la URL (p. ej. GET /api/articulos/99) no existe. Se traduce a 404.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
