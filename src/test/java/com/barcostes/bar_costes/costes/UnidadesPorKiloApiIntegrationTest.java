package com.barcostes.bar_costes.costes;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * V10, de punta a punta: se compra por kilo y se gasta por unidades.
 * Ejemplo acordado: 1 kg a 8 EUR del que salen 25 tiras -> 0,32 EUR la tira; 6 tiras -> 1,92 EUR.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UnidadesPorKiloApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private final String sufijo = " " + UUID.randomUUID().toString().substring(0, 8);

    @Test
    void laRecetaCuentaUnidadesYElCosteSaleDelKilo() throws Exception {
        int tiras = producto("Tiras de pollo");
        precio(bolsaDeKilo(tiras), "8.00");
        int plato = receta();

        // Sin el dato: 400 que explica qué falta.
        json(post("/api/elaboraciones/" + plato + "/ingredientes"), ingrediente(tiras, 6, "UNID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("unidadMedida"))
                .andExpect(jsonPath("$.errores[0].mensaje").value(containsString("cuántas unidades salen de 1 kg")));

        indicar(tiras, "25").andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadesPorKilo").value(25))
                .andExpect(jsonPath("$.unidadBase").value("KG"));
        crear("/api/elaboraciones/" + plato + "/ingredientes", ingrediente(tiras, 6, "UNID"));

        mvc.perform(get("/api/elaboraciones/" + plato + "/escandallo"))
                .andExpect(jsonPath("$.completo").value(true))
                .andExpect(jsonPath("$.ingredientes[0].unidadBase").value("UNID"))
                .andExpect(jsonPath("$.ingredientes[0].costePorUnidadBase").value(0.32))
                .andExpect(jsonPath("$.ingredientes[0].coste").value(1.92))
                .andExpect(jsonPath("$.costeTotal").value(1.92));
    }

    @Test
    void elComparadorDaElCosteDeCadaUnidadYDeLaRacion() throws Exception {
        int tiras = producto("Tiras de pollo");
        precio(bolsaDeKilo(tiras), "8.00");
        indicar(tiras, "25").andExpect(status().isOk());
        crear("/api/productos/" + tiras + "/raciones", racion("Ración", 6, "UNID"));
        crear("/api/productos/" + tiras + "/raciones", racion("Tapa", 100, "G"));

        mvc.perform(get("/api/productos/" + tiras + "/comparador"))
                .andExpect(jsonPath("$.unidadesPorKilo").value(25))
                .andExpect(jsonPath("$.filas[0].unidadBase").value("KG"))
                .andExpect(jsonPath("$.filas[0].costePorUnidadBaseConIva").value(8.00))
                .andExpect(jsonPath("$.filas[0].costePorUnidadSueltaConIva").value(0.32))
                .andExpect(jsonPath("$.filas[0].raciones[?(@.nombre=='Ración')].racionesPorFormato").value(4))
                .andExpect(jsonPath("$.filas[0].raciones[?(@.nombre=='Ración')].costePorRacionConIva").value(1.92))
                .andExpect(jsonPath("$.filas[0].raciones[?(@.nombre=='Tapa')].costePorRacionConIva").value(0.80));
    }

    /** 1/7 no es exacto: convertir la ración a kilos daría 6,99 y se perdería una unidad al truncar. */
    @Test
    void noSePierdeUnaUnidadPorRedondeo() throws Exception {
        int bollos = producto("Bollos");
        precio(bolsaDeKilo(bollos), "7.00");
        indicar(bollos, "7").andExpect(status().isOk());
        crear("/api/productos/" + bollos + "/raciones", racion("Bollo", 1, "UNID"));

        mvc.perform(get("/api/productos/" + bollos + "/comparador"))
                .andExpect(jsonPath("$.filas[0].raciones[0].racionesPorFormato").value(7))
                .andExpect(jsonPath("$.filas[0].raciones[0].costePorRacionConIva").value(1.00));
    }

    /** La receta se escribió antes que la primera compra: fijó UNID y bloqueaba comprar por kilo. */
    @Test
    void unaRecetaPorUnidadesAnteriorALaCompraSeDesbloquea() throws Exception {
        int croquetas = producto("Croquetas");
        int plato = receta();
        crear("/api/elaboraciones/" + plato + "/ingredientes", ingrediente(croquetas, 6, "UNID"));
        json(post("/api/articulos"), articulo(croquetas, "KG")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].mensaje").value(containsString("cuántas unidades salen de 1 kg")));

        indicar(croquetas, "40").andExpect(status().isOk());
        precio(bolsaDeKilo(croquetas), "10.00");

        mvc.perform(get("/api/elaboraciones/" + plato + "/escandallo"))
                .andExpect(jsonPath("$.ingredientes[0].coste").value(1.50)); // 10 / 40 * 6
    }

    @Test
    void noSePuedeQuitarElDatoSiAlgoSeCuentaPorUnidades() throws Exception {
        int tiras = producto("Tiras de pollo");
        bolsaDeKilo(tiras);
        indicar(tiras, "25").andExpect(status().isOk());
        int racion = crear("/api/productos/" + tiras + "/raciones", racion("Ración", 6, "UNID"));

        mvc.perform(delete("/api/productos/" + tiras + "/unidades-por-kilo")).andExpect(status().isConflict());

        mvc.perform(delete("/api/productos/" + tiras + "/raciones/" + racion)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/productos/" + tiras + "/unidades-por-kilo")).andExpect(status().isNoContent());
        mvc.perform(get("/api/productos/" + tiras))
                .andExpect(jsonPath("$.unidadesPorKilo").value(nullValue()))
                .andExpect(jsonPath("$.unidadBase").value("KG")); // la bolsa sigue siendo de 1 kg
    }

    @Test
    void validaciones() throws Exception {
        int tiras = producto("Tiras de pollo");
        indicar(tiras, "0").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("unidadesPorKilo"));
        indicar(tiras, "null").andExpect(status().isBadRequest());
        indicar(999_999_999, "25").andExpect(status().isNotFound());

        int huevos = producto("Huevos");
        crear("/api/articulos", articulo(huevos, "UNID"));
        indicar(huevos, "16").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("unidadesPorKilo"));
    }

    // ---------- Ayudas ----------

    private ResultActions indicar(int producto, String valor) throws Exception {
        return json(put("/api/productos/" + producto + "/unidades-por-kilo"), "{\"unidadesPorKilo\": " + valor + "}");
    }

    private int producto(String nombre) throws Exception {
        return crear("/api/productos", "{\"nombre\": \"" + nombre + sufijo + "\", \"idTipoIva\": 2}");
    }

    private int receta() throws Exception {
        return crear("/api/elaboraciones", "{\"nombre\": \"Plato" + sufijo + "\", \"idTipoIvaVenta\": 2}");
    }

    private int bolsaDeKilo(int producto) throws Exception {
        return crear("/api/articulos", articulo(producto, "KG"));
    }

    private void precio(int articulo, String importe) throws Exception {
        int proveedor = crear("/api/proveedores", "{\"nombre\": \"Proveedor" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        crear("/api/precios", """
                {"idArticulo": %d, "idProveedor": %d, "fecha": "2026-11-20", "importe": %s}"""
                .formatted(articulo, proveedor, importe));
    }

    private static String articulo(int producto, String unidad) {
        return """
                {"idProducto": %d, "formato": "Bolsa", "unidadesPorFormato": 1,
                 "contenidoPorUnidad": 1, "unidadMedida": "%s"}""".formatted(producto, unidad);
    }

    private static String ingrediente(int producto, int cantidad, String unidad) {
        return "{\"idProducto\": %d, \"cantidad\": %d, \"unidadMedida\": \"%s\"}".formatted(producto, cantidad, unidad);
    }

    private static String racion(String nombre, int cantidad, String unidad) {
        return "{\"nombre\": \"%s\", \"cantidad\": %d, \"unidadMedida\": \"%s\"}".formatted(nombre, cantidad, unidad);
    }

    private ResultActions json(MockHttpServletRequestBuilder req, String body) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int crear(String url, String body) throws Exception {
        String r = json(post(url), body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }
}
