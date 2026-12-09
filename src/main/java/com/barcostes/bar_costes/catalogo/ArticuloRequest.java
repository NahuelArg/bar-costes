package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * DTO de entrada para POST /api/articulos.
 *
 * Ejemplo:
 * {
 *   "idProducto": 1, "formato": "Caja", "unidadesPorFormato": 24,
 *   "contenidoPorUnidad": 330, "unidadMedida": "ML"
 * }
 *
 * Principio "fallar pronto" (fail fast): las restricciones replican los CHECK y
 * tamaños de la tabla articulo (V1). Así el error se detecta aquí y devolvemos 400
 * con un mensaje claro, en lugar de que PostgreSQL rechace el INSERT y acabe en 500.
 * La base de datos sigue siendo la última línea de defensa (defense in depth).
 */
public record ArticuloRequest(
        @NotNull(message = "es obligatorio")
        Integer idProducto,

        @NotBlank(message = "es obligatorio")
        @Size(max = 30, message = "no puede superar los 30 caracteres")
        String formato,

        // @Positive = estrictamente > 0 (CHECK unidades_por_formato > 0).
        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que 0")
        Integer unidadesPorFormato,

        // @Digits limita la ENTRADA a 7 enteros y 3 decimales (330 ML, 0.75 L).
        // La columna es más amplia (NUMERIC(12,4) desde V6), así que siempre cabe.
        @NotNull(message = "es obligatorio")
        @Positive(message = "debe ser mayor que 0")
        @Digits(integer = 7, fraction = 3, message = "admite como máximo 7 dígitos enteros y 3 decimales")
        BigDecimal contenidoPorUnidad,

        @NotNull(message = "es obligatorio")
        UnidadMedida unidadMedida) {
}
