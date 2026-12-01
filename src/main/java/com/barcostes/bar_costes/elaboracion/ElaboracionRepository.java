package com.barcostes.bar_costes.elaboracion;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ElaboracionRepository extends JpaRepository<Elaboracion, Integer> {

    boolean existsByNombreIgnoreCase(String nombre);

    /** Para el PUT: ¿hay OTRA elaboración (id distinto) con ese nombre? */
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Integer id);
}
