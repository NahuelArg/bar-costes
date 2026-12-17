package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * POST /api/productos/{id}/raciones
 * Ejemplo: { "nombre": "Caña", "cantidad": 500, "unidadMedida": "ML" }
 * El producto va en la URL, no en el cuerpo: la ración es un sub-recurso del producto.
 */
public record RacionRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 30, message = "no puede superar los 30 caracteres")
        String nombre,

        @NotNull(message = "es obligatoria")
        @Positive(message = "debe ser mayor que 0")
        @Digits(integer = 7, fraction = 3, message = "admite como máximo 7 dígitos enteros y 3 decimales")
        BigDecimal cantidad,

        @NotNull(message = "es obligatoria")
        UnidadMedida unidadMedida) {
}
