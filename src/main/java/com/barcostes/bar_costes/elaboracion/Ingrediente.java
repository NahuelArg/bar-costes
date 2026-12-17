package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import com.barcostes.bar_costes.catalogo.Producto;
import com.barcostes.bar_costes.catalogo.UnidadMedida;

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

/** Una línea de la receta: "25 G de Jamón serrano". */
@Entity
@Table(name = "ingrediente")
public class Ingrediente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ingrediente")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_elaboracion", nullable = false)
    private Elaboracion elaboracion;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_producto", nullable = false)
    private Producto producto;

    @Column(name = "cantidad", nullable = false, precision = 12, scale = 4)
    private BigDecimal cantidad;

    @Enumerated(EnumType.STRING)
    @Column(name = "unidad_medida", nullable = false, length = 10)
    private UnidadMedida unidadMedida;

    // Merma de este ingrediente EN ESTA RECETA (pelar, cocer...). null = la del producto. Ver V7.
    @Column(name = "merma_porcentaje", precision = 12, scale = 4)
    private BigDecimal mermaPorcentaje;

    protected Ingrediente() {
    }

    public Ingrediente(Elaboracion elaboracion, Producto producto, BigDecimal cantidad, UnidadMedida unidadMedida,
                       BigDecimal mermaPorcentaje) {
        this.elaboracion = elaboracion;
        this.producto = producto;
        this.cantidad = cantidad;
        this.unidadMedida = unidadMedida;
        this.mermaPorcentaje = mermaPorcentaje;
    }

    /**
     * Merma que se aplica al calcular el coste: la propia de la receta si se indicó,
     * si no la general del producto (que suele ser la de servirlo tal cual: espuma, derrames).
     */
    public BigDecimal mermaEfectiva() {
        return mermaPorcentaje != null ? mermaPorcentaje : producto.getMermaPorcentaje();
    }

    /** 25 G -> 0.025 KG (exacto). */
    public BigDecimal cantidadEnUnidadBase() {
        return cantidad.multiply(unidadMedida.factorABase());
    }

    public Integer getId() { return id; }
    public Elaboracion getElaboracion() { return elaboracion; }
    public Producto getProducto() { return producto; }
    public BigDecimal getCantidad() { return cantidad; }
    public UnidadMedida getUnidadMedida() { return unidadMedida; }
    /** La merma propia de la receta, o null si usa la del producto (ver mermaEfectiva). */
    public BigDecimal getMermaPorcentaje() { return mermaPorcentaje; }
}
