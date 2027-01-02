package com.barcostes.bar_costes.compras.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.barcostes.bar_costes.compras.domain.model.EstadisticasCompras.PorProducto;
import com.barcostes.bar_costes.compras.domain.model.EstadisticasCompras.PorProveedor;
import com.barcostes.bar_costes.compras.domain.model.LineaComprada.Formato;
import com.barcostes.bar_costes.compras.domain.model.PeriodoCompras.Rango;

class EstadisticasComprasTest {

    private static final Formato CAJA = new Formato(1, "Caja", 24, new BigDecimal("330"), "ML");
    private static final Formato BARRIL = new Formato(2, "Barril", 1, new BigDecimal("50"), "L");

    @ParameterizedTest
    @CsvSource({
            "DIA,    2027-01-02, 2027-01-02, 2027-01-02",
            "SEMANA, 2027-01-02, 2026-12-28, 2027-01-03",   // sábado: la semana cruza de año
            "SEMANA, 2026-12-28, 2026-12-28, 2027-01-03",   // lunes: empieza ese mismo día
            "SEMANA, 2027-01-03, 2026-12-28, 2027-01-03",   // domingo: aún es la misma semana
            "MES,    2028-02-10, 2028-02-01, 2028-02-29",   // bisiesto
            "ANIO,   2027-01-02, 2027-01-01, 2027-12-31"})
    void cadaPeriodoAbarcaSusDias(PeriodoCompras periodo, LocalDate fecha, LocalDate desde, LocalDate hasta) {
        assertThat(periodo.que(fecha)).isEqualTo(new Rango(desde, hasta));
    }

    @Test
    void sumaPorProductoYSeparaPorProveedorYFormato() {
        EstadisticasCompras e = EstadisticasCompras.de(List.of(
                cerveza(10, "2026-12-01", 1, "Makro", CAJA, "7.92", "10", "180"),
                cerveza(11, "2026-12-09", 1, "Makro", CAJA, "7.92", "1", "29"),
                cerveza(12, "2026-12-05", 2, "Bebidas Norte", BARRIL, "50", "2", "220")));

        assertThat(e.gastado()).isEqualByComparingTo("429");
        assertThat(e.numeroCompras()).isEqualTo(3);
        assertThat(e.productos()).hasSize(1);
        PorProducto cerveza = e.productos().getFirst();
        assertThat(cerveza.cantidad()).isEqualByComparingTo("187.12");      // 11 x 7,92 + 2 x 50
        assertThat(cerveza.precioMedio()).isEqualByComparingTo("2.2926");   // 429 / 187,12 por litro

        // Primero donde más se ha gastado
        assertThat(cerveza.compras()).extracting(PorProveedor::proveedor).containsExactly("Bebidas Norte", "Makro");
        PorProveedor makro = cerveza.compras().get(1);
        assertThat(makro.cantidad()).isEqualByComparingTo("11");
        assertThat(makro.gastado()).isEqualByComparingTo("209");
        assertThat(makro.precioMedio()).isEqualByComparingTo("19");         // ponderado: no (18 + 29) / 2
        assertThat(makro.precioMinimo()).isEqualByComparingTo("18");
        assertThat(makro.precioMaximo()).isEqualByComparingTo("29");
        assertThat(makro.ultimaCompra()).isEqualTo("2026-12-09");
    }

    @Test
    void variasLineasDelMismoTicketSonUnaCompraYLosProductosVanDeMayorAMenorGasto() {
        EstadisticasCompras e = EstadisticasCompras.de(List.of(
                linea(1, 7, "Jamón", "KG", "1", "2.5", "30"),
                linea(1, 8, "Aceite", "L", "5", "2", "50")));
        assertThat(e.numeroCompras()).isEqualTo(1);
        assertThat(e.productos()).extracting(PorProducto::nombre).containsExactly("Aceite", "Jamón");
    }

    @Test
    void noSumaKilosConUnidadesDelMismoProducto() {
        EstadisticasCompras e = EstadisticasCompras.de(List.of(
                linea(1, 7, "Croquetas", "KG", "1", "2", "20"),
                linea(2, 7, "Croquetas", "UNID", "50", "1", "15")));
        assertThat(e.productos()).extracting(PorProducto::unidadBase).containsExactly("KG", "UNID");
    }

    @Test
    void sinComprasTodoEsCero() {
        EstadisticasCompras e = EstadisticasCompras.de(List.of());
        assertThat(e.gastado()).isZero();
        assertThat(e.numeroCompras()).isZero();
        assertThat(e.productos()).isEmpty();
    }

    private static LineaComprada cerveza(int albaran, String fecha, int idProveedor, String proveedor, Formato formato,
                                         String contenido, String cantidad, String importe) {
        return new LineaComprada(albaran, LocalDate.parse(fecha), idProveedor, proveedor, 5, "Cerveza", "CERVEZAS",
                formato, new BigDecimal(contenido), "L", new BigDecimal(cantidad), new BigDecimal(importe));
    }

    private static LineaComprada linea(int albaran, int idProducto, String producto, String unidad, String contenido,
                                       String cantidad, String importe) {
        return new LineaComprada(albaran, LocalDate.parse("2026-12-01"), 1, "Makro", idProducto, producto, "OTROS",
                new Formato(idProducto, "X", 1, new BigDecimal(contenido), unidad), new BigDecimal(contenido), unidad,
                new BigDecimal(cantidad), new BigDecimal(importe));
    }
}
