package com.barcostes.bar_costes.catalogo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * DTO de entrada (request) para POST /api/productos.
 *
 * Las anotaciones son de Bean Validation (Jakarta Validation). No hacen nada solas:
 * se activan cuando el controlador marca el parámetro con @Valid. Si alguna falla,
 * Spring lanza MethodArgumentNotValidException y GlobalExceptionHandler responde 400.
 *
 * Ejemplo de JSON válido: { "nombre": "Cerveza", "idTipoIva": 3 }
 */
public record ProductoRequest(
        // @NotBlank: ni null, ni "", ni "   ". @Size replica el VARCHAR(100) de la tabla.
        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "no puede superar los 100 caracteres")
        String nombre,

        // Usamos Integer (objeto) y no int (primitivo): si el cliente omite el campo,
        // un int valdría 0 en silencio; un Integer vale null y @NotNull lo detecta.
        @NotNull(message = "es obligatorio")
        Integer idTipoIva,

        // Opcional: si no se envía, el producto queda en "OTROS". Así los clientes que
        // aún no conocen este campo siguen funcionando (compatibilidad hacia atrás).
        CategoriaProducto categoria) {
}
