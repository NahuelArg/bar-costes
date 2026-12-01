package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import com.barcostes.bar_costes.catalogo.UnidadMedida;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** POST /api/elaboraciones/{id}/ingredientes   Ejemplo: { "idProducto": 7, "cantidad": 25, "unidadMedida": "G" } */
public record IngredienteRequest(
        @NotNull(message = "es obligatorio")
        Integer idProducto,

        @NotNull(message = "es obligatoria")
        @Positive(message = "debe ser mayor que 0")
        @Digits(integer = 7, fraction = 3, message = "admite como máximo 7 dígitos enteros y 3 decimales")
        BigDecimal cantidad,

        @NotNull(message = "es obligatoria")
        UnidadMedida unidadMedida) {
}
