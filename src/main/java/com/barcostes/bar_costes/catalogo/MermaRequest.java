package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * PUT /api/productos/{id}/merma   Ejemplo: { "mermaPorcentaje": 8 }
 *
 * @DecimalMax(value = "100", inclusive = false): estrictamente menor que 100.
 * Una merma del 100 % significaría que no se vende nada y provocaría una
 * división por cero al calcular el coste por ración.
 */
public record MermaRequest(
        @NotNull(message = "es obligatoria")
        @PositiveOrZero(message = "debe ser mayor o igual que 0")
        @DecimalMax(value = "100", inclusive = false, message = "debe ser menor que 100")
        @Digits(integer = 3, fraction = 2, message = "admite como máximo 2 decimales")
        BigDecimal mermaPorcentaje) {
}
