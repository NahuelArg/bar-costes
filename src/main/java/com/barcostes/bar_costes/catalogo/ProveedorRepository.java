package com.barcostes.bar_costes.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProveedorRepository extends JpaRepository<Proveedor, Integer> {

    /** Para no crear duplicados: "makro" y "Makro" son el mismo proveedor. */
    Optional<Proveedor> findFirstByNombreIgnoreCase(String nombre);
}
