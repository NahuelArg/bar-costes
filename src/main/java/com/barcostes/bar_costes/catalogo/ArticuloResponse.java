package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

/**
 * DTO de salida (Data Transfer Object): lo que la API devuelve en JSON.
 *
 * ¿Por qué no devolver la entidad Articulo directamente?
 *  1. La entidad tiene relaciones LAZY: serializarla fuera de la transacción lanza
 *     LazyInitializationException (tenemos open-in-view=false, que es lo recomendado).
 *  2. Desacopla el contrato de la API del modelo de base de datos: podemos cambiar
 *     la tabla sin romper a los clientes.
 *  3. Elegimos qué exponemos: aquí "aplanamos" el producto a idProducto + nombreProducto.
 *
 * Un record (Java 16+) es una clase inmutable con constructor, getters, equals,
 * hashCode y toString generados automáticamente. Ideal para DTOs.
 */
public record ArticuloResponse(
        Integer id,
        Integer idProducto,
        String nombreProducto,
        String formato,
        Integer unidadesPorFormato,
        BigDecimal contenidoPorUnidad,
        UnidadMedida unidadMedida,
        CategoriaProducto categoria) {   // la del producto: para agrupar los formatos en la app

    /** Método factoría estático (static factory method) que convierte entidad -> DTO. */
    public static ArticuloResponse from(Articulo articulo) {
        return new ArticuloResponse(
                articulo.getId(),
                articulo.getProducto().getId(),
                articulo.getProducto().getNombre(), // ya cargado gracias al @EntityGraph
                articulo.getFormato(),
                articulo.getUnidadesPorFormato(),
                articulo.getContenidoPorUnidad(),
                articulo.getUnidadMedida(),
                articulo.getProducto().getCategoria());
    }
}
