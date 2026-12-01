package com.barcostes.bar_costes.catalogo;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "producto")
public class Producto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_producto")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tipo_iva", nullable = false)
    private TipoIva tipoIva;

    // Merma estimada en % (0 a <100). Ver V3__raciones_y_merma.sql.
    // Se inicializa a 0 en Java igual que el DEFAULT de la BD, para que un producto
    // recién creado con "new" tenga el mismo valor que tendría leído de la base de datos.
    @Column(name = "merma_porcentaje", nullable = false, precision = 5, scale = 2)
    private BigDecimal mermaPorcentaje = BigDecimal.ZERO;

    // Familia del producto para agrupar listas. EnumType.STRING: se guarda el nombre ("LICORES").
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(name = "categoria", nullable = false, length = 30)
    private CategoriaProducto categoria = CategoriaProducto.OTROS;

    protected Producto(){}

    public Producto(String nombre, TipoIva tipoIva){
        this(nombre, tipoIva, CategoriaProducto.OTROS);
    }

    public Producto(String nombre, TipoIva tipoIva, CategoriaProducto categoria){
        this.nombre = nombre;
        this.tipoIva = tipoIva;
        this.categoria = categoria == null ? CategoriaProducto.OTROS : categoria;
    }

    public Integer getId(){
        return id;
    }

    public String getNombre(){
        return nombre;
    }

    public TipoIva getTipoIva(){
        return tipoIva;
    }

    /** Cambia los datos editables (la merma tiene su propio método y endpoint). */
    public void actualizar(String nombre, TipoIva tipoIva, CategoriaProducto categoria){
        this.nombre = nombre;
        this.tipoIva = tipoIva;
        this.categoria = categoria == null ? CategoriaProducto.OTROS : categoria;
    }

    public CategoriaProducto getCategoria(){
        return categoria;
    }

    public BigDecimal getMermaPorcentaje(){
        return mermaPorcentaje;
    }

    /**
     * Método de negocio en lugar de un setter genérico: el nombre dice QUÉ cambia
     * y es el único punto por el que se modifica la merma (encapsulación).
     * La validación del rango la hacen el DTO (@DecimalMin/@DecimalMax) y el CHECK de la BD.
     */
    public void cambiarMerma(BigDecimal nuevaMerma){
        this.mermaPorcentaje = nuevaMerma;
    }

}
