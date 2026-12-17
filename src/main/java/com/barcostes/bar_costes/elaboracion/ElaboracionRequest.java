package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * POST y PUT /api/elaboraciones
 * Ejemplo: { "nombre": "Pintxo de jamón", "idTipoIvaVenta": 2, "precioVenta": 2.50, "foodCostObjetivo": 30 }
 *          { "nombre": "Tortilla", "idTipoIvaVenta": 2, "precioVenta": 2.20, "racionesPorLote": 8 }
 *
 * precioVenta y foodCostObjetivo son opcionales: pueden ir a null o no enviarse.
 * Las anotaciones como @PositiveOrZero consideran válido el null (solo @NotNull lo
 * rechaza), así que "opcional pero, si viene, válido" sale solo.
 */
public record ElaboracionRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "no puede superar los 100 caracteres")
        String nombre,

        @NotNull(message = "es obligatorio")
        Integer idTipoIvaVenta,

        @PositiveOrZero(message = "debe ser mayor o igual que 0")
        @Digits(integer = 8, fraction = 2, message = "admite como máximo 2 decimales")
        BigDecimal precioVenta,

        @Positive(message = "debe ser mayor que 0")
        @DecimalMax(value = "100", message = "no puede superar 100")
        @Digits(integer = 3, fraction = 2, message = "admite como máximo 2 decimales")
        BigDecimal foodCostObjetivo,

        // Opcional (null = 1): cuántas raciones salen de la receta. Tortilla entera -> 8 pinchos.
        @Positive(message = "debe ser mayor que 0")
        @Digits(integer = 6, fraction = 2, message = "admite como máximo 2 decimales")
        BigDecimal racionesPorLote) {
}
