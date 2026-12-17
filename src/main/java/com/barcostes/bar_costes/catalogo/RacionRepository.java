package com.barcostes.bar_costes.catalogo;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RacionRepository extends JpaRepository<Racion, Integer> {

    /** Raciones de un producto, de mayor a menor (caña antes que zurito). Usa el índice UNIQUE. */
    List<Racion> findByProductoIdOrderByCantidadDesc(Integer idProducto);

    boolean existsByProductoIdAndNombreIgnoreCase(Integer idProducto, String nombre);

    /** Para el PUT: ¿hay OTRA ración (id distinto) del producto con ese nombre? */
    boolean existsByProductoIdAndNombreIgnoreCaseAndIdNot(Integer idProducto, String nombre, Integer id);

    /** Al borrar un producto se borran sus raciones (no tienen sentido sin él). */
    void deleteByProductoId(Integer idProducto);
}
