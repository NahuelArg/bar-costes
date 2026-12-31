package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.barcostes.bar_costes.compras.domain.model.EstadoAlbaran;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Fila de la tabla albaran. Es un detalle de infraestructura: el dominio (Albaran) no la
 * conoce. El adaptador traduce de una a otra (mapping). Por eso aquí no hay reglas, solo datos.
 */
@Entity
@Table(name = "albaran")
class AlbaranJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_albaran")
    Integer id;

    @Column(name = "id_proveedor")
    Integer idProveedor;

    @Column(name = "numero_documento", length = 50)
    String numeroDocumento;

    @Column(name = "fecha_albaran")
    LocalDate fecha;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 12)
    EstadoAlbaran estado;

    @Column(name = "total_documento", precision = 12, scale = 4)
    BigDecimal totalDocumento;

    // JSONB: Hibernate lo trata como JSON y PostgreSQL lo valida al guardar.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "extraccion_ia", updatable = false)
    String extraccionIa;

    @Column(name = "creado_en", nullable = false, updatable = false)
    Instant creadoEn;

    @Column(name = "confirmado_en")
    Instant confirmadoEn;

    /*
     * Optimistic locking (bloqueo optimista). Hibernate añade "AND version = ?" a cada UPDATE
     * y la sube en 1. Si otra transacción ya la cambió, el UPDATE no encuentra la fila y
     * Hibernate lanza un error de concurrencia en lugar de pisar los cambios del otro.
     */
    @Version
    @Column(name = "version", nullable = false)
    int version;

    // orphanRemoval: quitar una línea de la lista la borra de la BD.
    @OneToMany(mappedBy = "albaran", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("numeroLinea ASC")
    List<AlbaranLineaJpaEntity> lineas = new ArrayList<>();

    protected AlbaranJpaEntity() {
    }
}
