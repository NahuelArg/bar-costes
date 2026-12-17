package com.barcostes.bar_costes.comun;

/**
 * Un servicio externo del que dependemos no está disponible o no está configurado
 * (p. ej. la API de IA sin clave o sin conexión). Se traduce a 503 Service Unavailable:
 * no es culpa de la petición del usuario y puede funcionar más tarde.
 */
public class ServicioNoDisponibleException extends RuntimeException {

    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }
}
