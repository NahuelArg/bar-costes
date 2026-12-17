package com.barcostes.bar_costes.elaboracion;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredienteRepository extends JpaRepository<Ingrediente, Integer> {

    /**
     * Ingredientes de una receta con su producto Y el tipo de IVA del producto en la
     * misma consulta (los dos se leen al calcular): evita el problema N+1.
     * "producto.tipoIva" navega dos relaciones.
     */
    @EntityGraph(attributePaths = {"producto", "producto.tipoIva"})
    List<Ingrediente> findByElaboracionIdOrderByIdAsc(Integer idElaboracion);

    boolean existsByElaboracionIdAndProductoId(Integer idElaboracion, Integer idProducto);
}
