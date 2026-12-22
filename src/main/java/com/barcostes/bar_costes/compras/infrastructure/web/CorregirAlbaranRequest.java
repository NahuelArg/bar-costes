package com.barcostes.bar_costes.compras.infrastructure.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * PUT /api/albaranes/{id}: el borrador entero, corregido (semántica PUT: reemplaza).
 * Ejemplo:
 * { "version": 0, "idProveedor": 1, "numeroDocumento": "A-123", "fecha": "2026-12-17",
 *   "totalDocumento": 54.00,
 *   "lineas": [ { "numeroLinea": 1, "descripcionOriginal": "MAHOU 24x33", "idArticulo": 17,
 *                 "cantidad": 3, "importe": 54.00 } ] }
 */
public record CorregirAlbaranRequest(
        @NotNull(message = "es obligatoria") Integer version,
        Integer idProveedor,
        @Size(max = 50, message = "admite como máximo 50 caracteres") String numeroDocumento,
        LocalDate fecha,
        @PositiveOrZero(message = "debe ser mayor o igual que 0")
        @Digits(integer = 8, fraction = 2, message = "admite como máximo 2 decimales") BigDecimal totalDocumento,
        @NotNull(message = "es obligatorio") @Size(max = 200, message = "admite como máximo 200 líneas")
        List<@Valid @NotNull LineaRequest> lineas) {

    public record LineaRequest(
            @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor que 0")
            @jakarta.validation.constraints.Max(value = 32767, message = "es demasiado grande") Integer numeroLinea,
            @NotBlank(message = "es obligatoria") @Size(max = 200, message = "admite como máximo 200 caracteres")
            String descripcionOriginal,
            Integer idArticulo,
            @NotNull(message = "es obligatoria") @Positive(message = "debe ser mayor que 0")
            @Digits(integer = 8, fraction = 4, message = "admite como máximo 4 decimales") BigDecimal cantidad,
            @NotNull(message = "es obligatorio") @PositiveOrZero(message = "debe ser mayor o igual que 0")
            @Digits(integer = 8, fraction = 2, message = "admite como máximo 2 decimales") BigDecimal importe) {
    }
}
