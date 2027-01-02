package com.barcostes.bar_costes.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;

/**
 * "De 1 kg salen 25 tiras": el producto se sigue COMPRANDO en una sola magnitud (KG),
 * pero se puede GASTAR por unidades. Test unitario, sin Spring ni base de datos.
 */
class ProductoUnidadesPorKiloTest {

    private static final BigDecimal VEINTICINCO = new BigDecimal("25");

    private static Producto medidoEn(UnidadMedida unidad) {
        Producto p = new Producto("Tiras de pollo", null);
        p.adoptarUnidad(unidad, "unidadMedida");
        return p;
    }

    @Test
    void sinElDatoNoSePuedeGastarPorUnidadesYElMensajeExplicaQueFalta() {
        Producto p = medidoEn(UnidadMedida.KG);

        assertThatThrownBy(() -> p.usarUnidad(UnidadMedida.UNID, "unidadMedida"))
                .isInstanceOf(ReferenciaInvalidaException.class)
                .hasMessageContaining("cuántas unidades salen de 1 kg");
    }

    @Test
    void conElDatoSeGastaPorUnidadesYSigueMidiendoseEnKilos() {
        Producto p = medidoEn(UnidadMedida.KG);
        p.indicarUnidadesPorKilo(VEINTICINCO, false);

        p.usarUnidad(UnidadMedida.UNID, "unidadMedida");

        assertThat(p.getUnidadBase()).contains(UnidadMedida.KG);
    }

    @Test
    void comprarloPorUnidadesSigueProhibido() {
        Producto p = medidoEn(UnidadMedida.KG);
        p.indicarUnidadesPorKilo(VEINTICINCO, false);

        assertThatThrownBy(() -> p.adoptarUnidad(UnidadMedida.UNID, "unidadMedida"))
                .isInstanceOf(ReferenciaInvalidaException.class);
    }

    @Test
    void unProductoSinUnidadPasaAMedirseEnKilos() {
        Producto p = new Producto("Croquetas", null);
        p.indicarUnidadesPorKilo(VEINTICINCO, false);
        assertThat(p.getUnidadBase()).contains(UnidadMedida.KG);
    }

    @Test
    void siSoloSeUsabaPorUnidadesPasaAKilos() {
        // La receta se escribió antes que la primera compra: "6 unidades" fijó UNID.
        Producto p = medidoEn(UnidadMedida.UNID);
        p.indicarUnidadesPorKilo(VEINTICINCO, false);
        assertThat(p.getUnidadBase()).contains(UnidadMedida.KG);
    }

    @Test
    void siYaSeCompraPorUnidadesOSeMideEnLitrosSeRechaza() {
        assertThatThrownBy(() -> medidoEn(UnidadMedida.UNID).indicarUnidadesPorKilo(VEINTICINCO, true))
                .isInstanceOf(ReferenciaInvalidaException.class);
        assertThatThrownBy(() -> medidoEn(UnidadMedida.L).indicarUnidadesPorKilo(VEINTICINCO, false))
                .isInstanceOf(ReferenciaInvalidaException.class);
    }

    @Test
    void liberarLaUnidadNoPierdeElDato() {
        // Editar el único formato libera y vuelve a adoptar la unidad: el dato debe sobrevivir.
        Producto p = medidoEn(UnidadMedida.KG);
        p.indicarUnidadesPorKilo(VEINTICINCO, false);
        p.liberarUnidad(0);
        assertThat(p.getUnidadBase()).contains(UnidadMedida.KG);
        assertThat(p.getUnidadesPorKilo()).contains(VEINTICINCO);
    }

    @Test
    void factorDeCompraAGasto() {
        Producto p = medidoEn(UnidadMedida.KG);
        assertThat(p.factorDeGasto(UnidadMedida.KG, UnidadMedida.G)).contains(BigDecimal.ONE);
        assertThat(p.factorDeGasto(UnidadMedida.KG, UnidadMedida.UNID)).isEmpty();

        p.indicarUnidadesPorKilo(VEINTICINCO, false);
        assertThat(p.factorDeGasto(UnidadMedida.G, UnidadMedida.UNID)).contains(VEINTICINCO);
        assertThat(p.factorDeGasto(UnidadMedida.KG, UnidadMedida.ML)).isEmpty();
    }
}
