package com.barcostes.bar_costes.shared.domain;

/**
 * Se rompe una regla del dominio (p. ej. confirmar un albarán que ya está confirmado).
 *
 * Java puro: el dominio no sabe nada de HTTP. Es la capa web (GlobalExceptionHandler)
 * la que decide que esto es un 409 Conflict. Así la regla se puede probar con un test
 * unitario normal, sin arrancar Spring.
 */
public class ReglaDeNegocioException extends RuntimeException {

    public ReglaDeNegocioException(String mensaje) {
        super(mensaje);
    }
}
