package com.barcostes.bar_costes.compras.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.barcostes.bar_costes.compras.domain.model.Albaran;
import com.barcostes.bar_costes.compras.domain.model.Albaran.Cabecera;
import com.barcostes.bar_costes.compras.domain.model.LineaAlbaran;
import com.barcostes.bar_costes.compras.domain.port.AlbaranRepositoryPort;

/**
 * Dos pantallas cargan el MISMO borrador (versión 0) y guardan una detrás de otra.
 * Sin @Transactional a propósito: cada guardado es una transacción real que llega a la BD,
 * como pasaría con dos peticiones HTTP.
 */
@SpringBootTest
class AlbaranConcurrenciaTest {

    @Autowired
    private AlbaranRepositoryPort albaranes;

    @Test
    void laSegundaPantallaNoPisaLosCambiosDeLaPrimera() {
        int id = albaranes.guardarNuevo(Albaran.nuevoBorrador(new Cabecera(null, null, null, null),
                List.of(linea("ORIGINAL"))), null).getId().orElseThrow();

        Albaran movil = albaranes.buscar(id).orElseThrow();
        Albaran ordenador = albaranes.buscar(id).orElseThrow();
        assertThat(movil.getVersion()).isEqualTo(ordenador.getVersion()).isZero();

        movil.corregir(movil.getCabecera(), List.of(linea("DEL MÓVIL")));
        assertThat(albaranes.guardar(movil).getVersion()).isEqualTo(1);

        ordenador.corregir(ordenador.getCabecera(), List.of(linea("DEL ORDENADOR")));
        assertThatThrownBy(() -> albaranes.guardar(ordenador))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        // Gana el primero: en la BD sigue lo del móvil
        assertThat(albaranes.buscar(id).orElseThrow().getLineas().getFirst().descripcionOriginal())
                .isEqualTo("DEL MÓVIL");
    }

    private static LineaAlbaran linea(String texto) {
        return new LineaAlbaran(1, texto, null, BigDecimal.ONE, BigDecimal.TEN);
    }
}
