package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * PUT /api/productos/{id}/unidades-por-kilo   Ejemplo: { "unidadesPorKilo": 25 }
 * Admite decimales porque es una media (dos bolsas de 25 y 26 -> 25,5).
 */
public record UnidadesPorKiloRequest(
        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que 0")
        @Digits(integer = 5, fraction = 2, message = "admite como máximo 5 dígitos enteros y 2 decimales")
        BigDecimal unidadesPorKilo) {
}
