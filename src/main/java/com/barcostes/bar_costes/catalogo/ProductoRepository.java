package com.barcostes.bar_costes.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductoRepository extends JpaRepository<Producto, Integer> {

    /** Para no crear duplicados al dar de alta productos desde un ticket. */
    java.util.Optional<Producto> findFirstByNombreIgnoreCase(String nombre);

    /*
     * ¿Se usa el producto en alguna receta? Es una consulta SQL nativa (nativeQuery)
     * sobre la tabla "ingrediente" en lugar de usar IngredienteRepository: así el
     * paquete catalogo no depende del paquete elaboracion (evitamos un ciclo entre
     * paquetes: elaboracion ya depende de catalogo). Usa el índice idx_ingrediente_producto.
     */
    @Query(value = "select exists (select 1 from ingrediente where id_producto = :idProducto)",
           nativeQuery = true)
    boolean seUsaEnRecetas(@Param("idProducto") Integer idProducto);

    /*
     * Cuántos artículos, raciones e ingredientes usan el producto (decide si su unidad
     * base se puede corregir). Nativa por el mismo motivo que seUsaEnRecetas. Hibernate
     * vacía (flush) los cambios pendientes antes de una consulta nativa, así que cuenta
     * lo que hay en esta transacción, no lo que había al empezar.
     */
    @Query(value = """
            select (select count(*) from articulo    where id_producto = :idProducto)
                 + (select count(*) from racion      where id_producto = :idProducto)
                 + (select count(*) from ingrediente where id_producto = :idProducto)
            """, nativeQuery = true)
    long contarUsos(@Param("idProducto") Integer idProducto);

    /** ¿Alguna ración o receta cuenta el producto por unidades? Nativa por el mismo motivo. */
    @Query(value = """
            select exists (select 1 from racion      where id_producto = :idProducto and unidad_medida = 'UNID')
                or exists (select 1 from ingrediente where id_producto = :idProducto and unidad_medida = 'UNID')
            """, nativeQuery = true)
    boolean seGastaPorUnidades(@Param("idProducto") Integer idProducto);

    /** ¿Algún formato del producto aparece en un albarán? Nativa por el mismo motivo. */
    @Query(value = """
            select exists (select 1 from albaran_linea l join articulo a on a.id_articulo = l.id_articulo
                           where a.id_producto = :idProducto)
            """, nativeQuery = true)
    boolean seUsaEnAlbaranes(@Param("idProducto") Integer idProducto);
}
