package com.barcostes.bar_costes.compras.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.barcostes.bar_costes.compras.domain.model.Albaran.Cabecera;
import com.barcostes.bar_costes.shared.domain.ReglaDeNegocioException;

/** Tests unitarios puros: sin Spring ni base de datos, tardan milisegundos. */
class AlbaranTest {

    private static final Instant AHORA = Instant.parse("2026-12-17T12:00:00Z");
    private static final LocalDate HOY = LocalDate.of(2026, 12, 17);

    private static LineaAlbaran linea(int n, Integer idArticulo, String cantidad, String importe) {
        return new LineaAlbaran(n, "Línea " + n, idArticulo, new BigDecimal(cantidad), new BigDecimal(importe));
    }

    private static Albaran borradorCompleto() {
        return Albaran.nuevoBorrador(new Cabecera(1, "A-123", HOY, new BigDecimal("100.00")),
                List.of(linea(1, 10, "3", "100.00")));
    }

    @Nested
    class Confirmar {

        @Test
        void unBorradorCompletoPasaAConfirmado() {
            Albaran a = borradorCompleto();
            a.confirmar(AHORA);
            assertThat(a.getEstado()).isEqualTo(EstadoAlbaran.CONFIRMADO);
            assertThat(a.getConfirmadoEn()).contains(AHORA);
        }

        @Test
        void confirmarDosVecesDaError() {
            Albaran a = borradorCompleto();
            a.confirmar(AHORA);
            assertThatThrownBy(() -> a.confirmar(AHORA))
                    .isInstanceOf(ReglaDeNegocioException.class)
                    .hasMessageContaining("ya está CONFIRMADO");
        }

        @Test
        void listaTodoLoQueFaltaDeUnaVez() {
            Albaran a = Albaran.nuevoBorrador(new Cabecera(null, null, null, null),
                    List.of(linea(1, 10, "1", "5"), linea(2, null, "2", "8")));

            assertThatThrownBy(() -> a.confirmar(AHORA))
                    .isInstanceOfSatisfying(AlbaranIncompletoException.class, e -> assertThat(e.getProblemas())
                            .containsExactly("falta el proveedor", "falta la fecha",
                                    "la línea 2 ('Línea 2') no tiene formato del catálogo"));
            assertThat(a.getEstado()).isEqualTo(EstadoAlbaran.BORRADOR_IA);
        }

        @Test
        void sinLineasNoSeConfirma() {
            Albaran a = Albaran.nuevoBorrador(new Cabecera(1, null, HOY, null), List.of());
            assertThatThrownBy(() -> a.confirmar(AHORA))
                    .isInstanceOfSatisfying(AlbaranIncompletoException.class,
                            e -> assertThat(e.getProblemas()).containsExactly("no tiene líneas"));
        }
    }

    @Nested
    class CorregirYAnular {

        @Test
        void unBorradorSeCorrigeEntero() {
            Albaran a = Albaran.nuevoBorrador(new Cabecera(null, null, null, null), List.of(linea(1, null, "1", "5")));
            a.corregir(new Cabecera(2, "B-9", HOY, null), List.of(linea(1, 10, "1", "5"), linea(2, 11, "2", "4")));
            assertThat(a.getCabecera().idProveedor()).isEqualTo(2);
            assertThat(a.getLineas()).hasSize(2);
        }

        @Test
        void unConfirmadoNoSeCorrigeNiSeAnula() {
            Albaran a = borradorCompleto();
            a.confirmar(AHORA);
            assertThatThrownBy(() -> a.corregir(a.getCabecera(), a.getLineas()))
                    .isInstanceOf(ReglaDeNegocioException.class);
            assertThatThrownBy(a::anular).isInstanceOf(ReglaDeNegocioException.class);
        }

        @Test
        void unAnuladoNoSeConfirma() {
            Albaran a = borradorCompleto();
            a.anular();
            assertThatThrownBy(() -> a.confirmar(AHORA)).hasMessageContaining("ya está ANULADO");
        }

        @Test
        void lasLineasNoSePuedenCambiarDesdeFuera() {
            Albaran a = borradorCompleto();
            assertThatThrownBy(() -> a.getLineas().clear()).isInstanceOf(UnsupportedOperationException.class);
        }

        @Test
        void numeroDeLineaRepetidoNoSeAdmite() {
            assertThatThrownBy(() -> Albaran.nuevoBorrador(new Cabecera(1, null, HOY, null),
                    List.of(linea(1, 10, "1", "5"), linea(1, 11, "1", "5"))))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class Importes {

        @Test
        void importePorFormatoConCuatroDecimales() {
            assertThat(linea(1, 10, "3", "100.00").importePorFormato()).isEqualByComparingTo("33.3333");
        }

        @Test
        void descuadreEntreTotalYLineas() {
            Albaran a = Albaran.nuevoBorrador(new Cabecera(1, null, HOY, new BigDecimal("60.00")),
                    List.of(linea(1, 10, "1", "50.00"), linea(2, 11, "1", "5.50")));
            assertThat(a.descuadre()).hasValueSatisfying(d -> assertThat(d).isEqualByComparingTo("4.50"));
        }

        @Test
        void sinTotalNoHayDescuadre() {
            Albaran a = Albaran.nuevoBorrador(new Cabecera(1, null, HOY, null), List.of(linea(1, 10, "1", "5")));
            assertThat(a.descuadre()).isEmpty();
        }

        @Test
        void cantidadCeroOImporteNegativoNoSonValidos() {
            assertThatThrownBy(() -> linea(1, 10, "0", "5")).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> linea(1, 10, "1", "-1")).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
