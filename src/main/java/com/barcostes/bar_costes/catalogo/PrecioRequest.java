package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * DTO de entrada para POST /api/precios.
 *
 * Ejemplo: { "idArticulo": 1, "idProveedor": 2, "fecha": "2026-12-01", "importe": 18.50 }
 */
public record PrecioRequest(
        @NotNull(message = "es obligatorio")
        Integer idArticulo,

        @NotNull(message = "es obligatorio")
        Integer idProveedor,

        // Formato ISO-8601 "AAAA-MM-DD". Una fecha mal escrita ("01/12/2026")
        // la rechaza Jackson -> 400 desde GlobalExceptionHandler.
        @NotNull(message = "es obligatoria")
        LocalDate fecha,

        // Importe PAGADO, IVA incluido.
        // @PositiveOrZero = >= 0 (CHECK importe >= 0). Se permite 0 para muestras/regalos.
        // @Digits: lo que escribe una persona son euros con 2 decimales. La columna admite
        // más (NUMERIC(12,4) desde V6) para los precios que salen de dividir un albarán.
        @NotNull(message = "es obligatorio")
        @PositiveOrZero(message = "debe ser mayor o igual que 0")
        @Digits(integer = 8, fraction = 2, message = "admite como máximo 8 dígitos enteros y 2 decimales")
        BigDecimal importe) {
}
