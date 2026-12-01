package com.barcostes.bar_costes.comun;

/**
 * La petición es válida pero choca con el estado actual de los datos
 * (p. ej. un precio duplicado para el mismo articulo, proveedor y fecha). Se traduce a 409.
 */
public class ConflictoException extends RuntimeException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }
}
