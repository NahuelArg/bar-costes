package com.barcostes.bar_costes.catalogo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "tipo_iva")
public class TipoIva {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tipo_iva")
    private Integer id;

    @Column(name = "porcentaje", nullable = false, precision = 4, scale = 2)
    private BigDecimal porcentaje;

    protected TipoIva(){

    }

    public Integer getId(){
        return id;
    }

    public BigDecimal getPorcentaje(){
        return porcentaje;
    }
}
