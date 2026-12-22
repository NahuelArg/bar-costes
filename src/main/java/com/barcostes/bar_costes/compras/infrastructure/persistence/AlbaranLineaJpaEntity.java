package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.math.BigDecimal;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Fila de albaran_linea. Ver AlbaranJpaEntity. */
@Entity
@Table(name = "albaran_linea")
class AlbaranLineaJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_albaran_linea")
    Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_albaran", nullable = false)
    AlbaranJpaEntity albaran;

    @Column(name = "numero_linea", nullable = false)
    short numeroLinea;

    @Column(name = "descripcion_original", nullable = false, length = 200)
    String descripcionOriginal;

    // Solo el id: el módulo compras no usa la entidad Articulo de catalogo.
    @Column(name = "id_articulo")
    Integer idArticulo;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "propuesta_ia")
    String propuestaIa;

    @Column(name = "cantidad", nullable = false, precision = 12, scale = 4)
    BigDecimal cantidad;

    @Column(name = "importe", nullable = false, precision = 12, scale = 4)
    BigDecimal importe;

    protected AlbaranLineaJpaEntity() {
    }

    AlbaranLineaJpaEntity(AlbaranJpaEntity albaran) {
        this.albaran = albaran;
    }
}
