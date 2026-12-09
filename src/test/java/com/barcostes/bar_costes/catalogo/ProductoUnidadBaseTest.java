package com.barcostes.bar_costes.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.barcostes.bar_costes.comun.ReferenciaInvalidaException;

/**
 * Test unitario de la invariante "un producto se mide en una sola magnitud".
 * Sin Spring ni base de datos: Producto es un objeto Java normal, se crea con new.
 */
class ProductoUnidadBaseTest {

    private Producto cerveza() {
        return new Producto("Cerveza", null);
    }

    @Test
    void sinUsosNoTieneUnidadBase() {
        assertThat(cerveza().getUnidadBase()).isEmpty();
    }

    @Test
    void laPrimeraUnidadFijaLaBase() {
        Producto p = cerveza();
        p.adoptarUnidad(UnidadMedida.ML, "unidadMedida");
        assertThat(p.getUnidadBase()).contains(UnidadMedida.L);
    }

    @Test
    void admiteOtrasUnidadesDeLaMismaMagnitud() {
        Producto p = cerveza();
        p.adoptarUnidad(UnidadMedida.L, "unidadMedida");
        p.adoptarUnidad(UnidadMedida.ML, "unidadMedida"); // 330 ML sigue siendo volumen
        assertThat(p.getUnidadBase()).contains(UnidadMedida.L);
    }

    @Test
    void rechazaOtraMagnitudConElCampoDelError() {
        Producto p = cerveza();
        p.adoptarUnidad(UnidadMedida.L, "unidadMedida");

        assertThatThrownBy(() -> p.adoptarUnidad(UnidadMedida.G, "lineas[0].nuevoFormato.unidadMedida"))
                .isInstanceOf(ReferenciaInvalidaException.class)
                .hasMessageContaining("se mide en L")
                .extracting(e -> ((ReferenciaInvalidaException) e).getCampo())
                .isEqualTo("lineas[0].nuevoFormato.unidadMedida");
        // El rechazo no cambia el estado
        assertThat(p.getUnidadBase()).contains(UnidadMedida.L);
    }
}
