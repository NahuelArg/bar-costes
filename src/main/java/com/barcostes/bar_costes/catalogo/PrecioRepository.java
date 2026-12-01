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
}
