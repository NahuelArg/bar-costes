package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.time.LocalDate;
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

    boolean existsByIdProveedorAndNumeroDocumentoIgnoreCaseAndEstadoNot(
            Integer idProveedor, String numeroDocumento, EstadoAlbaran estado);

    @EntityGraph(attributePaths = "lineas")
    List<AlbaranJpaEntity> findByIdProveedorAndFechaAndEstado(
            Integer idProveedor, LocalDate fecha, EstadoAlbaran estado);

    /**
     * Líneas compradas entre dos fechas (ambas incluidas), solo de albaranes CONFIRMADOS.
     * Una única consulta con joins: nada de ir al catálogo línea a línea (N+1). El filtro
     * usa el índice parcial ix_albaran_confirmado_fecha (V9).
     */
    @Query("""
            select new com.barcostes.bar_costes.compras.infrastructure.persistence.LineaCompradaFila(
                a.id, a.fecha, pv.id, pv.nombre, p.id, p.nombre, p.categoria, ar.id, ar.formato,
                ar.unidadesPorFormato, ar.contenidoPorUnidad, ar.unidadMedida, l.cantidad, l.importe)
            from AlbaranLineaJpaEntity l
            join l.albaran a
            join Articulo ar on ar.id = l.idArticulo
            join ar.producto p
            join Proveedor pv on pv.id = a.idProveedor
            where a.estado = com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran.CONFIRMADO
              and a.fecha between :desde and :hasta
            """)
    List<LineaCompradaFila> lineasCompradas(@Param("desde") LocalDate desde, @Param("hasta") LocalDate hasta);
}
