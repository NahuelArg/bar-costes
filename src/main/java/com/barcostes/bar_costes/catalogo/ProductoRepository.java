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
}
