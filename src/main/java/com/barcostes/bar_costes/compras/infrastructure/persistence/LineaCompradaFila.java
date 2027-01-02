package com.barcostes.bar_costes.compras.infrastructure.persistence;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.barcostes.bar_costes.catalogo.CategoriaProducto;
import com.barcostes.bar_costes.catalogo.UnidadMedida;
import com.barcostes.bar_costes.compras.domain.model.LineaComprada;
import com.barcostes.bar_costes.costes.CalculadoraCostes;

/** Fila de la consulta lineasCompradas (proyección JPQL: solo las columnas que hacen falta). */
record LineaCompradaFila(Integer idAlbaran, LocalDate fecha, Integer idProveedor, String proveedor,
                         Integer idProducto, String producto, CategoriaProducto categoria,
                         Integer idArticulo, String envase, Integer unidades, BigDecimal contenido,
                         UnidadMedida unidadMedida, BigDecimal cantidad, BigDecimal importe) {

    LineaComprada aDominio() {
        return new LineaComprada(idAlbaran, fecha, idProveedor, proveedor, idProducto, producto, categoria.name(),
                new LineaComprada.Formato(idArticulo, envase, unidades, contenido, unidadMedida.name()),
                CalculadoraCostes.cantidadEnUnidadBase(unidades, contenido, unidadMedida),
                unidadMedida.unidadBase().name(), cantidad, importe);
    }
}
