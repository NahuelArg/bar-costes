package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** POST /api/elaboraciones/{id}/ingredientes   Ejemplo: { "idProducto": 7, "cantidad": 1000, "unidadMedida": "G", "mermaPorcentaje": 20 } */
public record IngredienteRequest(
        @NotNull(message = "es obligatorio")
        Integer idProducto,

        @NotNull(message = "es obligatoria")
        @Positive(message = "debe ser mayor que 0")
        @Digits(integer = 7, fraction = 3, message = "admite como máximo 7 dígitos enteros y 3 decimales")
        BigDecimal cantidad,

        @NotNull(message = "es obligatoria")
        UnidadMedida unidadMedida,

        // Opcional: merma de este ingrediente en esta receta (0 a <100). null = la del producto.
        @DecimalMin(value = "0", message = "no puede ser negativa")
        @DecimalMax(value = "100", inclusive = false, message = "debe ser menor que 100")
        @Digits(integer = 3, fraction = 2, message = "admite como máximo 2 decimales")
        BigDecimal mermaPorcentaje) {
}
