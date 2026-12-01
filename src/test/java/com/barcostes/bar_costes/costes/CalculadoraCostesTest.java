package com.barcostes.bar_costes.costes;

import static com.barcostes.bar_costes.catalogo.UnidadMedida.G;
import static com.barcostes.bar_costes.catalogo.UnidadMedida.KG;
import static com.barcostes.bar_costes.catalogo.UnidadMedida.L;
import static com.barcostes.bar_costes.catalogo.UnidadMedida.ML;
import static com.barcostes.bar_costes.catalogo.UnidadMedida.UNID;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.barcostes.bar_costes.catalogo.Articulo;
import com.barcostes.bar_costes.catalogo.Precio;
import com.barcostes.bar_costes.catalogo.Proveedor;
import com.barcostes.bar_costes.catalogo.TipoProveedor;
import com.barcostes.bar_costes.catalogo.UnidadMedida;

/**
 * Tests unitarios (unit tests) de las reglas de cálculo.
 *
 * No llevan @SpringBootTest: no arrancan Spring ni tocan la base de datos, por eso
 * tardan milisegundos. Es la base de la pirámide de tests (test pyramid): muchos
 * tests unitarios rápidos y pocos de integración, más lentos.
 *
 * Estructura de cada test: Arrange (preparar) / Act (ejecutar) / Assert (comprobar).
 *
 * Sobre las aserciones con BigDecimal:
 *  - isEqualTo(new BigDecimal("3.0000")) compara valor Y escala: comprueba también
 *    que el resultado tiene exactamente 4 decimales.
 *  - isEqualByComparingTo("0.5") compara solo el valor (0.5 == 0.500).
 * Siempre se construyen desde String ("3.0000"), nunca desde double.
 */
class CalculadoraCostesTest {

    private static BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }

    /** @Nested agrupa tests relacionados; en el informe aparecen como un árbol. */
    @Nested
    class UnidadBase {

        // Test parametrizado (parameterized test): el mismo test con varias filas de datos.
        @ParameterizedTest(name = "{0} -> base {1}, factor {2}")
        @CsvSource({
                "KG,   KG,   1",
                "G,    KG,   0.001",
                "L,    L,    1",
                "ML,   L,    0.001",
                "UNID, UNID, 1"
        })
        void cadaUnidadSabeSuBaseYSuFactor(UnidadMedida unidad, UnidadMedida base, String factor) {
            assertThat(unidad.unidadBase()).isEqualTo(base);
            assertThat(unidad.factorABase()).isEqualByComparingTo(factor);
        }

        @Test
        void quinientosGramosCuentanComoMedioKilo() {
            assertThat(CalculadoraCostes.cantidadEnUnidadBase(1, bd("500"), G)).isEqualByComparingTo("0.5");
        }
    }

    @Nested
    class CostePorUnidadBase {

        @Test
        void cajaDeOchoBolsasDeUnKilo() {
            // Ejemplo del enunciado: 24 / (8 * 1) = 3.00 EUR/KG
            BigDecimal coste = CalculadoraCostes.costePorUnidadBase(bd("24.00"), 8, bd("1"), KG);

            assertThat(coste).isEqualTo(bd("3.0000"));
            assertThat(CalculadoraCostes.paraMostrar(coste)).isEqualTo(bd("3.00"));
        }

        @Test
        void gramosSeConviertenAKilos() {
            // Bolsa de 500 G a 2,00 EUR -> 2 / 0.5 KG = 4.00 EUR/KG
            assertThat(CalculadoraCostes.costePorUnidadBase(bd("2.00"), 1, bd("500"), G))
                    .isEqualTo(bd("4.0000"));
        }

        @Test
        void mililitrosSeConviertenALitros() {
            // Caja de 24 x 330 ML = 7.92 L a 18,50 EUR -> 18.50 / 7.92 = 2.33585... -> 2.3359
            BigDecimal coste = CalculadoraCostes.costePorUnidadBase(bd("18.50"), 24, bd("330"), ML);

            assertThat(coste).isEqualTo(bd("2.3359"));
            assertThat(CalculadoraCostes.paraMostrar(coste)).isEqualTo(bd("2.34"));
        }

        @Test
        void litrosNoSeConvierten() {
            // 6 botellas de 1.5 L a 9,00 EUR -> 9 / 9 = 1.00 EUR/L
            assertThat(CalculadoraCostes.costePorUnidadBase(bd("9.00"), 6, bd("1.5"), L))
                    .isEqualTo(bd("1.0000"));
        }

        @Test
        void unidadesSueltas() {
            // Bandeja de 30 huevos a 6,00 EUR -> 0.20 EUR/UNID
            assertThat(CalculadoraCostes.costePorUnidadBase(bd("6.00"), 30, bd("1"), UNID))
                    .isEqualTo(bd("0.2000"));
        }

        @Test
        void importeCeroDaCosteCero() {
            // Importe 0 es válido (muestras, regalos) y no debe fallar.
            assertThat(CalculadoraCostes.costePorUnidadBase(BigDecimal.ZERO, 8, bd("1"), KG))
                    .isEqualTo(bd("0.0000"));
        }

        @Test
        void divisionPeriodicaSeRedondeaACuatroDecimales() {
            // 10 / 3 = 3.3333... Sin escala ni RoundingMode, BigDecimal.divide lanzaría ArithmeticException.
            assertThat(CalculadoraCostes.costePorUnidadBase(bd("10.00"), 3, bd("1"), UNID))
                    .isEqualTo(bd("3.3333"));
        }

        @Test
        void redondeoHalfUpEnElQuintoDecimal() {
            // 0.01 / 8 = 0.00125 -> HALF_UP da 0.0013 (HALF_EVEN, el "redondeo bancario", daría 0.0012)
            assertThat(CalculadoraCostes.costePorUnidadBase(bd("0.01"), 8, bd("1"), UNID))
                    .isEqualTo(bd("0.0013"));
        }
    }

    @Nested
    class ConIva {

        @Test
        void ivaDelDiezPorCiento() {
            // 24 * 1.10 = 26.40 / 8 KG = 3.30 EUR/KG
            assertThat(CalculadoraCostes.costePorUnidadBaseConIva(bd("24.00"), 8, bd("1"), KG, bd("10.00")))
                    .isEqualTo(bd("3.3000"));
        }

        @Test
        void ivaDelVeintiunoPorCientoConMililitros() {
            // 18.50 * 1.21 = 22.385 / 7.92 L = 2.82638... -> 2.8264
            assertThat(CalculadoraCostes.costePorUnidadBaseConIva(bd("18.50"), 24, bd("330"), ML, bd("21.00")))
                    .isEqualTo(bd("2.8264"));
        }

        @Test
        void importeCeroConIvaSigueSiendoCero() {
            assertThat(CalculadoraCostes.costePorUnidadBaseConIva(BigDecimal.ZERO, 1, bd("1"), UNID, bd("21.00")))
                    .isEqualByComparingTo("0");
        }
    }

    @Nested
    class PresentacionADosDecimales {

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
                "3.0000, 3.00",
                "2.3359, 2.34",
                "0.1250, 0.13",  // el 5 redondea hacia arriba (HALF_UP)
                "0.1249, 0.12"
        })
        void redondeaHalfUpADosDecimales(String interno, String mostrado) {
            assertThat(CalculadoraCostes.paraMostrar(bd(interno))).isEqualTo(bd(mostrado));
        }
    }

    @Nested
    class PrecioVigente {

        // Articulo y proveedor de prueba: el cálculo no usa sus ids, así que no hace falta la BD.
        private final Articulo articulo = new Articulo(null, "Caja", 8, bd("1"), KG);
        private final Proveedor proveedor = new Proveedor("Proveedor test", TipoProveedor.MAYORISTA);

        private Precio precio(String fecha, String importe) {
            return new Precio(articulo, proveedor, LocalDate.parse(fecha), bd(importe));
        }

        // Desordenado a propósito: el resultado no debe depender del orden de la lista.
        private final List<Precio> historial = List.of(
                precio("2026-11-15", "12.00"),
                precio("2026-12-20", "9.00"),   // futuro respecto a "hoy"
                precio("2026-10-01", "10.00"),
                precio("2026-12-01", "11.00"));

        @Test
        void eligeElMasRecienteSinPasarDeHoy() {
            assertThat(CalculadoraCostes.precioVigente(historial, LocalDate.parse("2026-12-10")))
                    .get().extracting(Precio::getImporte).isEqualTo(bd("11.00"));
        }

        @Test
        void unPrecioConFechaDeHoyYaEsVigente() {
            assertThat(CalculadoraCostes.precioVigente(historial, LocalDate.parse("2026-12-01")))
                    .get().extracting(Precio::getImporte).isEqualTo(bd("11.00"));
        }

        @Test
        void ignoraLosPreciosFuturos() {
            // El 30/11 el de 01/12 y el de 20/12 aún no aplican -> vigente el de 15/11.
            assertThat(CalculadoraCostes.precioVigente(historial, LocalDate.parse("2026-11-30")))
                    .get().extracting(Precio::getImporte).isEqualTo(bd("12.00"));
        }

        @Test
        void sinPreciosAnterioresNoHayVigente() {
            assertThat(CalculadoraCostes.precioVigente(historial, LocalDate.parse("2026-09-30"))).isEmpty();
        }

        @Test
        void historialVacioNoTieneVigente() {
            assertThat(CalculadoraCostes.precioVigente(List.of(), LocalDate.parse("2026-12-01"))).isEmpty();
        }
    }
}
