package com.barcostes.bar_costes.catalogo;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrecioRepository extends JpaRepository<Precio, Integer> {

    /*
     * Consulta derivada (derived query): Spring Data lee el nombre del método y
     * genera el SQL. Este nombre se traduce a algo como:
     *
     *   SELECT count(*) > 0 FROM precio
     *   WHERE id_articulo = ? AND id_proveedor = ? AND fecha = ?
     *
     * "Articulo" + "Id" navega a precio.articulo.id; "exists" devuelve boolean.
     */
    boolean existsByArticuloIdAndProveedorIdAndFecha(Integer idArticulo, Integer idProveedor, LocalDate fecha);

    /** Para el PUT: ¿hay OTRO precio (id distinto) con el mismo articulo, proveedor y fecha? */
    boolean existsByArticuloIdAndProveedorIdAndFechaAndIdNot(Integer idArticulo, Integer idProveedor,
                                                             LocalDate fecha, Integer id);

    /*
     * Borrado derivado (derived delete): Spring Data carga los precios y los borra uno a uno
     * con el EntityManager. Es más lento que un DELETE en bloque, pero mantiene al día la
     * caché de Hibernate (contexto de persistencia). Con un DELETE en bloque, un precio ya
     * cargado seguiría "vivo" en memoria apuntando a un artículo borrado y el flush fallaría.
     * Para los pocos precios de un formato, la diferencia de rendimiento no importa.
     */
    void deleteByArticuloId(Integer idArticulo);

    /** Los precios de todos los formatos de un producto (para borrar el producto entero). */
    void deleteByArticuloProductoId(Integer idProducto);

    /** Precio ya apuntado para ese artículo, proveedor y día (para actualizarlo en vez de duplicarlo). */
    java.util.Optional<Precio> findByArticuloIdAndProveedorIdAndFecha(Integer idArticulo, Integer idProveedor,
                                                                      LocalDate fecha);

    long countByProveedorId(Integer idProveedor);

    /*
     * Historial de precios con filtros OPCIONALES: si un parámetro llega null, la
     * condición "(:x is null or ...)" es verdadera y ese filtro no se aplica.
     * Así un solo método sirve para "todos", "de un artículo", "de un proveedor" o ambos.
     * Orden: los más recientes primero (lo que interesa ver en un historial).
     */
    @Query("""
            select p from Precio p
              join fetch p.articulo a
              join fetch a.producto
              join fetch p.proveedor pr
            where (:idArticulo is null or a.id = :idArticulo)
              and (:idProveedor is null or pr.id = :idProveedor)
            order by p.fecha desc, p.id desc
            """)
    List<Precio> buscar(@Param("idArticulo") Integer idArticulo, @Param("idProveedor") Integer idProveedor);

    /*
     * Historial de precios de TODOS los articulos de un producto, hasta una fecha.
     *
     * Cuando el nombre del método sería demasiado largo, se escribe la consulta en
     * JPQL (Java Persistence Query Language) con @Query. JPQL se parece a SQL pero
     * trabaja con entidades y atributos Java (Precio, p.articulo), no con tablas.
     *
     * "join fetch" trae articulo y proveedor en la MISMA consulta (como @EntityGraph):
     * evita el problema N+1 al leer p.getArticulo() y p.getProveedor() después.
     *
     * Filtramos fecha <= :hasta en la base de datos para no traer precios futuros;
     * la elección del más reciente por par se hace en Java (CalculadoraCostes).
     */
    @Query("""
            select p from Precio p
              join fetch p.articulo a
              join fetch p.proveedor
            where a.producto.id = :idProducto
              and p.fecha <= :hasta
            """)
    List<Precio> findHistorialDeProductoHasta(@Param("idProducto") Integer idProducto,
                                              @Param("hasta") LocalDate hasta);

    /*
     * El ÚLTIMO precio pagado de CADA producto hasta una fecha, en una sola consulta (una
     * por producto sería un N+1). "not exists" se lee: "no hay otro precio del mismo
     * producto más reciente que este". A igual fecha gana el último apuntado (id mayor):
     * es la misma regla que usa el escandallo.
     */
    @Query("""
            select p from Precio p
              join fetch p.articulo a
              join fetch p.proveedor
            where p.fecha <= :hasta
              and not exists (
                select 1 from Precio q
                where q.articulo.producto.id = a.producto.id
                  and q.fecha <= :hasta
                  and (q.fecha > p.fecha or (q.fecha = p.fecha and q.id > p.id)))
            """)
    List<Precio> findUltimoDeCadaProductoHasta(@Param("hasta") LocalDate hasta);
}
