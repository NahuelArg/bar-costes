package com.barcostes.bar_costes.lectura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.barcostes.bar_costes.catalogo.CategoriaProducto;
import com.barcostes.bar_costes.catalogo.TipoProveedor;
import com.barcostes.bar_costes.catalogo.UnidadMedida;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * POST /api/lecturas/confirmar: lo que la persona ha revisado y aprobado.
 *
 * @Valid en un campo hace que Bean Validation valide TAMBIÉN los objetos de dentro
 * (validación en cascada): cada línea y su formato nuevo. Los errores llegan con la
 * ruta del campo, p. ej. "lineas[2].importe".
 */
public record ConfirmarLecturaRequest(
        @NotNull(message = "es obligatorio") @Valid ProveedorElegido proveedor,
        @NotNull(message = "es obligatoria") LocalDate fecha,
        @Size(max = 50, message = "admite como máximo 50 caracteres") String numeroDocumento, // opcional
        @NotEmpty(message = "debe tener al menos una línea") @Valid List<LineaConfirmada> lineas) {

    /** Proveedor existente (id) o uno nuevo (nombre + tipo). Uno de los dos. */
    public record ProveedorElegido(
            Integer id,
            @Size(max = 100, message = "no puede superar los 100 caracteres") String nombreNuevo,
            TipoProveedor tipoNuevo) {
    }

    /** Formato existente (idArticulo) o uno nuevo (nuevoFormato). Uno de los dos. */
    public record LineaConfirmada(
            Integer idArticulo,
            @Valid NuevoFormato nuevoFormato,
            @NotNull(message = "es obligatorio")
            @PositiveOrZero(message = "debe ser mayor o igual que 0")
            @Digits(integer = 8, fraction = 2, message = "admite como máximo 2 decimales")
            BigDecimal importe,     // de UN formato, con IVA, como en el resto de la app
            // Sin valor por defecto a propósito: suponer "1" falsearía lo gastado sin que nadie lo viera.
            @NotNull(message = "es obligatoria")
            @Positive(message = "debe ser mayor que 0")
            @Digits(integer = 5, fraction = 3, message = "admite como máximo 3 decimales")
            BigDecimal cantidad,    // formatos comprados (3 cajas) o kilos si va al peso (3,556)
            @Size(max = 200, message = "admite como máximo 200 caracteres")
            String descripcion) {   // texto del documento; si no llega, el nombre del producto
    }

    /** Producto existente (idProducto) o nuevo (nombreProductoNuevo + idTipoIva). */
    public record NuevoFormato(
            Integer idProducto,
            @Size(max = 100, message = "no puede superar los 100 caracteres") String nombreProductoNuevo,
            Integer idTipoIva,
            CategoriaProducto categoria,   // para el producto nuevo; si no llega, OTROS
            @NotBlank(message = "es obligatorio") @Size(max = 30, message = "máximo 30 caracteres") String envase,
            @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor que 0") Integer unidadesPorFormato,
            @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor que 0")
            @Digits(integer = 7, fraction = 3, message = "máximo 3 decimales") BigDecimal contenidoPorUnidad,
            @NotNull(message = "es obligatoria") UnidadMedida unidadMedida) {
    }
}
