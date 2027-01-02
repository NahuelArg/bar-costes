package com.barcostes.bar_costes.compras;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * De la pantalla de leer ticket a las estadísticas: lo que se confirma queda como compra con
 * su cantidad. Fechas de 1990 para no mezclarse con datos de otros tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EstadisticasComprasApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private final String sufijo = " " + UUID.randomUUID().toString().substring(0, 8);
    private int proveedor;
    private int caja;

    @BeforeEach
    void catalogo() throws Exception {
        proveedor = crear("/api/proveedores", "{\"nombre\": \"Makro" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        int cerveza = crear("/api/productos", "{\"nombre\": \"Cerveza" + sufijo + "\", \"idTipoIva\": 3}");
        caja = crear("/api/articulos", """
                {"idProducto": %d, "formato": "Caja", "unidadesPorFormato": 24,
                 "contenidoPorUnidad": 330, "unidadMedida": "ML"}""".formatted(cerveza));
    }

    @Test
    void loConfirmadoCuentaConSuCantidadEnSuPeriodo() throws Exception {
        confirmar("1990-05-30", "\"A-1\"", "3", "18.00").andExpect(status().isOk());    // miércoles
        confirmar("1990-06-01", "\"A-2\"", "1", "22.00").andExpect(status().isOk());    // viernes, misma semana

        estadisticas("SEMANA", "1990-06-03")
                .andExpect(jsonPath("$.desde").value("1990-05-28"))
                .andExpect(jsonPath("$.hasta").value("1990-06-03"))
                .andExpect(jsonPath("$.gastado").value(76.00))
                .andExpect(jsonPath("$.numeroCompras").value(2))
                .andExpect(jsonPath("$.productos", hasSize(1)))
                .andExpect(jsonPath("$.productos[0].nombre").value("Cerveza" + sufijo))
                .andExpect(jsonPath("$.productos[0].unidadBase").value("L"))
                .andExpect(jsonPath("$.productos[0].cantidad").value(31.68))             // 4 x 7,92 L
                .andExpect(jsonPath("$.productos[0].gastado").value(76.00))
                .andExpect(jsonPath("$.productos[0].compras[0].proveedor").value("Makro" + sufijo))
                .andExpect(jsonPath("$.productos[0].compras[0].formato.envase").value("Caja"))
                .andExpect(jsonPath("$.productos[0].compras[0].cantidad").value(4))
                .andExpect(jsonPath("$.productos[0].compras[0].precioMedio").value(19.00))
                .andExpect(jsonPath("$.productos[0].compras[0].precioMinimo").value(18.00))
                .andExpect(jsonPath("$.productos[0].compras[0].precioMaximo").value(22.00));

        estadisticas("DIA", "1990-05-30").andExpect(jsonPath("$.gastado").value(54.00));
        estadisticas("MES", "1990-06-15").andExpect(jsonPath("$.gastado").value(22.00));
        estadisticas("ANIO", "1990-12-31").andExpect(jsonPath("$.gastado").value(76.00));
        estadisticas("DIA", "1990-05-31").andExpect(jsonPath("$.productos", hasSize(0)));

        // El precio apuntado sigue siendo el de UNA caja, no el total de la línea
        mvc.perform(get("/api/precios").param("idArticulo", "" + caja))
                .andExpect(jsonPath("$[?(@.fecha == '1990-05-30')].importe").value(18.00));
    }

    @Test
    void losBorradoresYAnuladosNoCuentan() throws Exception {
        for (String estado : new String[] {"BORRADOR_IA", "ANULADO"}) {
            Integer id = jdbc.queryForObject("INSERT INTO albaran (id_proveedor, fecha_albaran, estado) "
                    + "VALUES (?, DATE '1990-05-30', ?) RETURNING id_albaran", Integer.class, proveedor, estado);
            jdbc.update("INSERT INTO albaran_linea (id_albaran, numero_linea, descripcion_original, id_articulo, "
                    + "cantidad, importe) VALUES (?, 1, 'X', ?, 1, 10)", id, caja);
        }
        estadisticas("ANIO", "1990-05-30").andExpect(jsonPath("$.gastado").value(0));
    }

    @Test
    void elMismoDocumentoNoSeCuentaDosVeces() throws Exception {
        confirmar("1990-05-30", "\"A-1\"", "3", "18.00").andExpect(status().isOk());
        confirmar("1990-05-31", "\" a-1 \"", "3", "18.00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("ya está guardado")));
        estadisticas("MES", "1990-05-30").andExpect(jsonPath("$.gastado").value(54.00));
    }

    @Test
    void sinNumeroSeReconoceElTicketRepetidoPorSusLineas() throws Exception {
        confirmar("1990-05-30", "null", "3", "18.00").andExpect(status().isOk());
        confirmar("1990-05-30", "\"\"", "3", "18.00").andExpect(status().isConflict());
        confirmar("1990-05-30", "null", "2", "18.00").andExpect(status().isOk());      // otra cantidad
        confirmar("1990-05-31", "null", "3", "18.00").andExpect(status().isOk());      // otro día
        confirmar("1990-05-30", "\"T-9\"", "3", "18.00").andExpect(status().isOk());   // la persona pone el número
    }

    @Test
    void laCantidadEsObligatoriaYPositiva() throws Exception {
        confirmar("1990-05-30", "null", "null", "18.00").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("lineas[0].cantidad"));
        confirmar("1990-05-30", "null", "0", "18.00").andExpect(status().isBadRequest());
    }

    @Test
    void parametrosNoValidosDan400() throws Exception {
        mvc.perform(get("/api/compras/estadisticas").param("periodo", "SIGLO")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/compras/estadisticas").param("periodo", "MES").param("fecha", "ayer"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/compras/estadisticas").param("periodo", "MES")).andExpect(status().isOk());  // hoy
    }

    private ResultActions estadisticas(String periodo, String fecha) throws Exception {
        return mvc.perform(get("/api/compras/estadisticas").param("periodo", periodo).param("fecha", fecha))
                .andExpect(status().isOk());
    }

    private ResultActions confirmar(String fecha, String numeroJson, String cantidad, String precio) throws Exception {
        return mvc.perform(post("/api/lecturas/confirmar").contentType(MediaType.APPLICATION_JSON).content("""
                {"proveedor": {"id": %d}, "fecha": "%s", "numeroDocumento": %s,
                 "lineas": [{"idArticulo": %d, "cantidad": %s, "importe": %s, "descripcion": "MAHOU 24X33"}]}"""
                .formatted(proveedor, fecha, numeroJson, caja, cantidad, precio)));
    }

    private int crear(String url, String json) throws Exception {
        String r = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }
}
