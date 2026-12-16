package com.barcostes.bar_costes.catalogo;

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
 * V6: la unidad base del producto se fija con el primer uso y bloquea las unidades de
 * otra magnitud en artículos, raciones e ingredientes. Además, los importes guardan
 * 4 decimales (NUMERIC(12,4)).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UnidadBaseApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private final String sufijo = " " + UUID.randomUUID().toString().substring(0, 8);

    @Test
    void elPrimerArticuloFijaLaUnidadYLosDemasDebenSerCompatibles() throws Exception {
        int cerveza = crear("/api/productos", "{\"nombre\": \"Cerveza\", \"idTipoIva\": 3}");
        mvc.perform(get("/api/productos/" + cerveza)).andExpect(jsonPath("$.unidadBase").value(nullValue()));

        int barril = crear("/api/articulos", articulo(cerveza, "Barril", 1, "30", "L"));
        mvc.perform(get("/api/productos/" + cerveza)).andExpect(jsonPath("$.unidadBase").value("L"));

        // ML es volumen: compatible
        crear("/api/articulos", articulo(cerveza, "Caja", 24, "330", "ML"));

        // KG no: 400 con el campo y un mensaje que explica el motivo
        json(post("/api/articulos"), articulo(cerveza, "Saco", 1, "1", "KG"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("unidadMedida"))
                .andExpect(jsonPath("$.errores[0].mensaje").value(containsString("se mide en L")));

        // Editar un artículo a otra magnitud tampoco
        json(put("/api/articulos/" + barril), articulo(cerveza, "Barril", 1, "30", "KG"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void racionesEIngredientesRespetanLaUnidadDelProducto() throws Exception {
        int jamon = crear("/api/productos", "{\"nombre\": \"Jamón\", \"idTipoIva\": 2}");
        crear("/api/articulos", articulo(jamon, "Pieza", 1, "7", "KG"));

        json(post("/api/productos/" + jamon + "/raciones"),
                "{\"nombre\": \"Tapa\", \"cantidad\": 50, \"unidadMedida\": \"ML\"}")
                .andExpect(status().isBadRequest());
        crear("/api/productos/" + jamon + "/raciones", "{\"nombre\": \"Tapa\", \"cantidad\": 50, \"unidadMedida\": \"G\"}");

        int receta = crear("/api/elaboraciones", "{\"nombre\": \"Montadito" + sufijo + "\", \"idTipoIvaVenta\": 2}");
        json(post("/api/elaboraciones/" + receta + "/ingredientes"),
                "{\"idProducto\": " + jamon + ", \"cantidad\": 1, \"unidadMedida\": \"UNID\"}")
                .andExpect(status().isBadRequest());
        crear("/api/elaboraciones/" + receta + "/ingredientes",
                "{\"idProducto\": " + jamon + ", \"cantidad\": 25, \"unidadMedida\": \"G\"}");
    }

    @Test
    void unaRacionTambienPuedeFijarLaUnidad() throws Exception {
        int vino = crear("/api/productos", "{\"nombre\": \"Vino\", \"idTipoIva\": 3}");
        crear("/api/productos/" + vino + "/raciones", "{\"nombre\": \"Copa\", \"cantidad\": 150, \"unidadMedida\": \"ML\"}");
        mvc.perform(get("/api/productos/" + vino)).andExpect(jsonPath("$.unidadBase").value("L"));
    }

    @Test
    void siElArticuloEsElUnicoUsoSePuedeCorregirLaUnidad() throws Exception {
        // Error típico: "Harina" dada de alta por unidades cuando se compra por kilos.
        int harina = crear("/api/productos", "{\"nombre\": \"Harina\", \"idTipoIva\": 2}");
        int saco = crear("/api/articulos", articulo(harina, "Saco", 1, "1", "UNID"));

        json(put("/api/articulos/" + saco), articulo(harina, "Saco", 1, "25", "KG"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/productos/" + harina)).andExpect(jsonPath("$.unidadBase").value("KG"));

        // Con un segundo uso ya no: la ración depende de la unidad KG.
        crear("/api/productos/" + harina + "/raciones", "{\"nombre\": \"Cazo\", \"cantidad\": 100, \"unidadMedida\": \"G\"}");
        json(put("/api/articulos/" + saco), articulo(harina, "Saco", 1, "25", "L"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void siLaRacionEsElUnicoUsoSePuedeCorregirLaUnidad() throws Exception {
        int vino = crear("/api/productos", "{\"nombre\": \"Vino\", \"idTipoIva\": 3}");
        int copa = crear("/api/productos/" + vino + "/raciones", "{\"nombre\": \"Copa\", \"cantidad\": 1, \"unidadMedida\": \"UNID\"}");

        json(put("/api/productos/" + vino + "/raciones/" + copa),
                "{\"nombre\": \"Copa\", \"cantidad\": 150, \"unidadMedida\": \"ML\"}")
                .andExpect(status().isOk());
        mvc.perform(get("/api/productos/" + vino)).andExpect(jsonPath("$.unidadBase").value("L"));
    }

    @Test
    void alBorrarElUltimoUsoLaUnidadQuedaLibre() throws Exception {
        int tomate = crear("/api/productos", "{\"nombre\": \"Tomate\", \"idTipoIva\": 2}");
        int caja = crear("/api/articulos", articulo(tomate, "Caja", 1, "5", "KG"));
        mvc.perform(delete("/api/articulos/" + caja)).andExpect(status().isNoContent());
        mvc.perform(get("/api/productos/" + tomate)).andExpect(jsonPath("$.unidadBase").value(nullValue()));

        // Lo mismo con el último ingrediente de una receta.
        int receta = crear("/api/elaboraciones", "{\"nombre\": \"Ensalada" + sufijo + "\", \"idTipoIvaVenta\": 2}");
        int linea = crear("/api/elaboraciones/" + receta + "/ingredientes",
                "{\"idProducto\": " + tomate + ", \"cantidad\": 2, \"unidadMedida\": \"UNID\"}");
        mvc.perform(get("/api/productos/" + tomate)).andExpect(jsonPath("$.unidadBase").value("UNID"));
        mvc.perform(delete("/api/elaboraciones/" + receta + "/ingredientes/" + linea)).andExpect(status().isNoContent());
        mvc.perform(get("/api/productos/" + tomate)).andExpect(jsonPath("$.unidadBase").value(nullValue()));
    }

    @Test
    void laMermaGuardaCuatroDecimales() throws Exception {
        int producto = crear("/api/productos", "{\"nombre\": \"Ron\", \"idTipoIva\": 3}");
        json(put("/api/productos/" + producto + "/merma"), "{\"mermaPorcentaje\": 7.5}")
                .andExpect(status().isOk());
        mvc.perform(get("/api/productos/" + producto)).andExpect(jsonPath("$.mermaPorcentaje").value(7.5));
    }

    private static String articulo(int idProducto, String formato, int unidades, String contenido, String unidad) {
        return """
                {"idProducto": %d, "formato": "%s", "unidadesPorFormato": %d,
                 "contenidoPorUnidad": %s, "unidadMedida": "%s"}""".formatted(idProducto, formato, unidades, contenido, unidad);
    }

    private ResultActions json(MockHttpServletRequestBuilder req, String body) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int crear(String url, String body) throws Exception {
        String r = json(post(url), body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }
}
