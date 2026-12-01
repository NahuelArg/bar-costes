package com.barcostes.bar_costes.lectura;

/** Resumen de lo guardado al confirmar una lectura. */
public record ConfirmarLecturaResponse(
        int preciosNuevos,
        int preciosActualizados,   // ya había precio ese día: se corrige el importe
        int formatosCreados,
        int productosCreados,
        boolean proveedorCreado) {
}
