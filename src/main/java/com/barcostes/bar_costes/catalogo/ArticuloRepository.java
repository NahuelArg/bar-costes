package com.barcostes.bar_costes.catalogo;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repositorio (patrón Repository): la capa que habla con la base de datos.
 *
 * Al extender JpaRepository<Articulo, Integer>, Spring Data genera en tiempo de
 * ejecución la implementación de save, findById, findAll, deleteById... sin que
 * escribamos SQL. <Articulo, Integer> = <tipo de entidad, tipo de su id>.
 */
public interface ArticuloRepository extends JpaRepository<Articulo, Integer> {

    /*
     * Problema N+1 (N+1 query problem):
     * Producto es LAZY, así que findAll() normal hace 1 SELECT de articulos y luego,
     * al leer articulo.getProducto().getNombre() para la respuesta, 1 SELECT más por
     * cada articulo. Con 100 articulos = 101 consultas.
     *
     * @EntityGraph(attributePaths = "producto") le dice a Hibernate que traiga el
     * producto en la MISMA consulta con un JOIN. Resultado: 1 sola consulta.
     *
     * Sobrescribimos (@Override) los métodos heredados para que siempre lo usen.
     */
    @Override
    @EntityGraph(attributePaths = "producto")
    List<Articulo> findAll();

    @Override
    @EntityGraph(attributePaths = "producto")
    Optional<Articulo> findById(Integer id);

    /** ¿Se ha comprado ya el producto en algún formato? */
    boolean existsByProductoId(Integer idProducto);

    /** Borra los formatos de un producto (sus precios se borran antes). Ver PrecioRepository. */
    void deleteByProductoId(Integer idProducto);

    /*
     * Líneas de albarán que usan este formato. SQL nativo sobre la tabla del módulo compras
     * (como ProductoRepository.seUsaEnRecetas): catalogo no depende del paquete compras.
     */
    @org.springframework.data.jpa.repository.Query(
            value = "select count(*) from albaran_linea where id_articulo = :idArticulo", nativeQuery = true)
    long contarLineasAlbaran(@org.springframework.data.repository.query.Param("idArticulo") Integer idArticulo);
}
