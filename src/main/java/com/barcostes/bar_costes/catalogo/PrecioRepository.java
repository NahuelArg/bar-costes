package com.barcostes.bar_costes.catalogo;

import java.time.LocalDate;

import org.springframework.data.jpa.repository.JpaRepository;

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
}
