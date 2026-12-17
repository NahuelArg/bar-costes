package com.barcostes.bar_costes.catalogo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * DTO de entrada para POST /api/proveedores.
 * Ejemplo: { "nombre": "Makro", "tipo": "MAYORISTA" }
 */
public record ProveedorRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "no puede superar los 100 caracteres")
        String nombre,

        // Si llega un valor que no está en el enum ("TIENDA"), Jackson falla al
        // convertir el JSON y respondemos 400 con los valores permitidos
        // (ver GlobalExceptionHandler.jsonIlegible).
        @NotNull(message = "es obligatorio")
        TipoProveedor tipo) {
}
