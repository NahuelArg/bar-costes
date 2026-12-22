package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Lo que cuesta un articulo en un proveedor en una fecha concreta.
 *
 * Guardamos un histórico (una fila por fecha) en lugar de sobrescribir el precio:
 * así podremos ver cómo evoluciona el coste y comparar proveedores.
 *
 * Es una "tabla de unión con datos" (association entity): une Articulo y Proveedor
 * y además guarda fecha e importe. Por eso tiene dos @ManyToOne.
 */
@Entity
@Table(name = "precio",
        // Documenta en el código la restricción UNIQUE que ya existe en la migración V1.
        // No la crea (ddl-auto=validate); sirve como documentación para quien lea la clase.
        uniqueConstraints = @UniqueConstraint(columnNames = {"id_articulo", "id_proveedor", "fecha"}))
public class Precio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_precio")
    private Integer id;

    // Muchos precios -> un articulo (el mismo articulo tiene precios en varias fechas/proveedores).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_articulo", nullable = false)
    private Articulo articulo;

    // Muchos precios -> un proveedor.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_proveedor", nullable = false)
    private Proveedor proveedor;

    // LocalDate = fecha sin hora ni zona horaria; se mapea a la columna DATE.
    @Column(name = "fecha", nullable = false)
    private LocalDate fecha;

    // Lo PAGADO por el formato, IVA INCLUIDO (lo que pone el ticket o el total de la factura).
    // Dinero siempre en BigDecimal. NUMERIC(12,4) (V6): 4 decimales porque el precio por
    // formato puede salir de dividir un albarán (3 cajas por 100 EUR = 33,3333).
    @Column(name = "importe", nullable = false, precision = 12, scale = 4)
    private BigDecimal importe;

    // Línea de albarán de la que sale este precio (V9). null = alta manual.
    // Solo el id: catalogo no depende del módulo compras.
    @Column(name = "id_albaran_linea")
    private Integer idAlbaranLinea;

    protected Precio() {
    }

    public Precio(Articulo articulo, Proveedor proveedor, LocalDate fecha, BigDecimal importe) {
        this.articulo = articulo;
        this.proveedor = proveedor;
        this.fecha = fecha;
        this.importe = importe;
    }

    public void actualizar(Articulo articulo, Proveedor proveedor, LocalDate fecha, BigDecimal importe) {
        this.articulo = articulo;
        this.proveedor = proveedor;
        this.fecha = fecha;
        this.importe = importe;
    }

    /** Apunta de qué línea de albarán sale el importe (trazabilidad). */
    public void vincularALineaAlbaran(Integer idAlbaranLinea) {
        this.idAlbaranLinea = idAlbaranLinea;
    }

    public Integer getId() { return id; }
    public Integer getIdAlbaranLinea() { return idAlbaranLinea; }
    public Articulo getArticulo() { return articulo; }
    public Proveedor getProveedor() { return proveedor; }
    public LocalDate getFecha() { return fecha; }
    public BigDecimal getImporte() { return importe; }
}
