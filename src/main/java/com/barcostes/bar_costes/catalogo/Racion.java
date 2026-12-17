package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Cantidad en que se SIRVE un producto: "Caña" 500 ML, "Zurito" 350 ML,
 * "Copa" 150 ML... Es la otra cara del Articulo (cómo se COMPRA).
 *
 * Con las dos cosas se calcula el rendimiento (yield): cuántas raciones salen
 * de un formato de compra y cuánto cuesta cada una.
 */
@Entity
@Table(name = "racion")
public class Racion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_racion")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Column(name = "nombre", nullable = false, length = 30)
    private String nombre;

    @Column(name = "cantidad", nullable = false, precision = 12, scale = 4)
    private BigDecimal cantidad;

    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_medida", nullable = false, length = 10)
    private UnidadMedida unidadMedida;

    protected Racion() {
    }

    public Racion(Producto producto, String nombre, BigDecimal cantidad, UnidadMedida unidadMedida) {
        this.producto = producto;
        this.nombre = nombre;
        this.cantidad = cantidad;
        this.unidadMedida = unidadMedida;
    }

    /** Cantidad de la ración en la unidad base: 500 ML -> 0.5 L. Exacto (sin redondeo). */
    public BigDecimal cantidadEnUnidadBase() {
        return cantidad.multiply(unidadMedida.factorABase());
    }

    /** Cambia nombre y cantidad; el producto al que pertenece no cambia. */
    public void actualizar(String nombre, BigDecimal cantidad, UnidadMedida unidadMedida) {
        this.nombre = nombre;
        this.cantidad = cantidad;
        this.unidadMedida = unidadMedida;
    }

    public Integer getId() { return id; }
    public Producto getProducto() { return producto; }
    public String getNombre() { return nombre; }
    public BigDecimal getCantidad() { return cantidad; }
    public UnidadMedida getUnidadMedida() { return unidadMedida; }
}
