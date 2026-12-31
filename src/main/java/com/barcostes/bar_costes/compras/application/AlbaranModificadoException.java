package com.barcostes.bar_costes.compras.application;

/**
 * Otra pantalla guardó el albarán después de que esta lo cargara (optimistic locking).
 * Se responde 409 para no pisar sus cambios (lost update).
 */
public class AlbaranModificadoException extends RuntimeException {

    public AlbaranModificadoException(int id) {
        super("El albarán " + id + " ha cambiado desde que lo abriste (otra pantalla lo guardó). "
                + "Recárgalo para ver la última versión.");
    }
}
