package com.barcostes.bar_costes.catalogo;

import jakarta.persistence.*;

@Entity
@Table(name = "proveedor")

public class Proveedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proveedor")
    private Integer id;

    @Column(name= "nombre", nullable = false, length = 100)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoProveedor tipo;

    protected Proveedor(){}

    public Proveedor(String nombre, TipoProveedor tipo){
        this.nombre = nombre;
        this.tipo = tipo;
    }

    public void actualizar(String nombre, TipoProveedor tipo){
        this.nombre = nombre;
        this.tipo = tipo;
    }

    public Integer getId(){return id;}
    public String getNombre(){return nombre;}
    public TipoProveedor getTipo(){return tipo;}



}
