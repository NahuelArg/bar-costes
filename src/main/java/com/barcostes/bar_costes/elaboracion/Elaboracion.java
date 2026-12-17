package com.barcostes.bar_costes.elaboracion;

import java.math.BigDecimal;

import com.barcostes.bar_costes.catalogo.TipoIva;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Lo que se prepara y se vende: un pintxo, un plato, un bocadillo.
 * Se compone de ingredientes (productos del catálogo) y su coste se calcula al vuelo
 * con los precios vigentes: es el "escandallo".
 */
@Entity
@Table(name = "elaboracion")
public class Elaboracion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_elaboracion")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    // IVA de VENTA (hostelería: 10 %). Distinto del IVA de compra de cada ingrediente.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_iva_venta", nullable = false)
    private TipoIva tipoIvaVenta;

    // Opcionales (pueden ser null): sin @Column(nullable = false).
    @Column(name = "precio_venta", precision = 12, scale = 4)
    private BigDecimal precioVenta;        // precio en carta, IVA incluido

    @Column(name = "food_cost_objetivo", precision = 12, scale = 4)
    private BigDecimal foodCostObjetivo;   // % objetivo, p. ej. 30

    // Raciones que salen de la receta tal como está escrita (1 tortilla -> 8 pinchos). Ver V7.
    @Column(name = "raciones_por_lote", nullable = false, precision = 12, scale = 4)
    private BigDecimal racionesPorLote = BigDecimal.ONE;

    protected Elaboracion() {
    }

    public Elaboracion(String nombre, TipoIva tipoIvaVenta, BigDecimal precioVenta, BigDecimal foodCostObjetivo,
                       BigDecimal racionesPorLote) {
        actualizar(nombre, tipoIvaVenta, precioVenta, foodCostObjetivo, racionesPorLote);
    }

    /** Un único método de negocio para cambiar los datos (lo usan el constructor y el PUT). */
    public void actualizar(String nombre, TipoIva tipoIvaVenta, BigDecimal precioVenta, BigDecimal foodCostObjetivo,
                           BigDecimal racionesPorLote) {
        this.nombre = nombre;
        // null = no se indica: se conserva el valor actual (1 en una receta nueva). Así un
        // cliente que aún no conoce el campo no borra el rendimiento al editar el nombre.
        if (racionesPorLote != null) {
            this.racionesPorLote = racionesPorLote;
        }
        this.tipoIvaVenta = tipoIvaVenta;
        this.precioVenta = precioVenta;
        this.foodCostObjetivo = foodCostObjetivo;
    }

    public Integer getId() { return id; }
    public String getNombre() { return nombre; }
    public TipoIva getTipoIvaVenta() { return tipoIvaVenta; }
    public BigDecimal getPrecioVenta() { return precioVenta; }
    public BigDecimal getFoodCostObjetivo() { return foodCostObjetivo; }
    public BigDecimal getRacionesPorLote() { return racionesPorLote; }
}
