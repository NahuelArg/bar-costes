package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;

interface AlbaranJpaRepository extends JpaRepository<AlbaranJpaEntity, Integer> {

    // EntityGraph: trae las líneas en la MISMA consulta (evita el problema N+1).
    @EntityGraph(attributePaths = "lineas")
    @Query("select a from AlbaranJpaEntity a where a.id = :id")
    Optional<AlbaranJpaEntity> buscarConLineas(@Param("id") Integer id);

    @EntityGraph(attributePaths = "lineas")
    @Query("select distinct a from AlbaranJpaEntity a where :estado is null or a.estado = :estado order by a.id desc")
    List<AlbaranJpaEntity> listarConLineas(@Param("estado") EstadoAlbaran estado);
}
