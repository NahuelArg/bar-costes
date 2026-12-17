package com.barcostes.bar_costes.elaboracion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * Escandallo del pintxo de jamón de punta a punta, con los mismos números que
 * CalculadoraCostesTest.Escandallo (así ambos tests se respaldan mutuamente).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EscandalloApiIntegrationTest {

    @TestBean
    private Clock clock;

    static Clock clock() {
        ZoneId madrid = ZoneId.of("Europe/Madrid");
        return Clock.fixed(LocalDate.parse("2026-12-01").atStartOfDay(madrid).toInstant(), madrid);
    }

    @Autowired
    private MockMvc mvc;

    /**
     * Los nombres de elaboración son ÚNICOS en la BD y estos tests usan la base de datos
     * de desarrollo: si alguien ya creó "Pintxo de jamón" desde la app, el test fallaría
     * con 409. Un sufijo aleatorio hace el test independiente de los datos existentes.
     * (La solución de fondo es una BD aislada para tests, p. ej. con Testcontainers.)
     */
    private final String sufijo = " " + java.util.UUID.randomUUID().toString().substring(0, 8);

    @Test
    void pintxoDeJamonConPrecioSugeridoYMargen() throws Exception {
        // ---------- Catálogo ----------
        int jamon = crear("/api/productos", "{\"nombre\": \"Jamón serrano\", \"idTipoIva\": 2}");
        int pan = crear("/api/productos", "{\"nombre\": \"Pan\", \"idTipoIva\": 1}");
        int makro = crear("/api/proveedores", "{\"nombre\": \"Makro\", \"tipo\": \"MAYORISTA\"}");
        int panaderia = crear("/api/proveedores", "{\"nombre\": \"Panadería\", \"tipo\": \"SUPERMERCADO\"}");

        // Jamón: la última compra es la pieza con hueso 7 KG a 84 EUR (12 EUR/KG), el 20/11.
        // El loncheado (0,5 KG a 9 EUR = 18 EUR/KG) se compró antes, el 10/11: no cuenta.
        precio(articulo(jamon, "Pieza", 1, "7", "KG"), makro, "2026-11-20", "84.00");
        precio(articulo(jamon, "Sobre loncheado", 1, "500", "G"), makro, "2026-11-10", "9.00");
        precio(articulo(pan, "Barra", 1, "250", "G"), panaderia, "0.60");
        merma(jamon, "45");
        merma(pan, "10");

        // ---------- Receta ----------
        int pintxo = crear("/api/elaboraciones", """
                {"nombre": "Pintxo de jamón%s", "idTipoIvaVenta": 2, "precioVenta": 2.50, "foodCostObjetivo": 30}"""
                .formatted(sufijo));
        String ingredientes = "/api/elaboraciones/" + pintxo + "/ingredientes";
        crear(ingredientes, "{\"idProducto\": " + jamon + ", \"cantidad\": 25, \"unidadMedida\": \"G\"}");
        crear(ingredientes, "{\"idProducto\": " + pan + ", \"cantidad\": 30, \"unidadMedida\": \"G\"}");

        mvc.perform(get("/api/elaboraciones/" + pintxo + "/escandallo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ivaVentaPorcentaje").value(10))
                .andExpect(jsonPath("$.ingredientes[0].nombreProducto").value("Jamón serrano"))
                .andExpect(jsonPath("$.ingredientes[0].formato").value("Pieza"))    // el último pagado
                .andExpect(jsonPath("$.ingredientes[0].costePorUnidadBase").value(12.00))
                .andExpect(jsonPath("$.ingredientes[0].coste").value(0.55))         // 0.5455 con merma 45 %
                .andExpect(jsonPath("$.ingredientes[1].coste").value(0.08))
                .andExpect(jsonPath("$.costeTotal").value(0.63))                     // 0.6255
                .andExpect(jsonPath("$.completo").value(true))
                // Todo con IVA: coste (de lo pagado) y precio de carta
                .andExpect(jsonPath("$.precioSugerido").value(2.09))                // 0.6255 / 0.30 = 2.085
                .andExpect(jsonPath("$.margen").value(1.87))                        // 2.50 - 0.6255
                .andExpect(jsonPath("$.foodCost").value(25.02));                    // 0.6255 / 2.50
    }

    /**
     * V7: tortilla entera -> 8 pinchos, merma propia de la patata en esta receta y coste
     * con el ÚLTIMO precio pagado aunque haya uno anterior más barato.
     */
    @Test
    void tortillaPorRacionConMermaPropiaYUltimoPrecioPagado() throws Exception {
        int patata = crear("/api/productos", "{\"nombre\": \"Patata\", \"idTipoIva\": 1}");
        int huevo = crear("/api/productos", "{\"nombre\": \"Huevo\", \"idTipoIva\": 1}");
        int makro = crear("/api/proveedores", "{\"nombre\": \"Makro\", \"tipo\": \"MAYORISTA\"}");
        int fruteria = crear("/api/proveedores", "{\"nombre\": \"Frutería\", \"tipo\": \"SUPERMERCADO\"}");

        int saco = articulo(patata, "Saco", 1, "10", "KG");
        precio(saco, fruteria, "2026-11-01", "8.00");   // más barato, pero más antiguo
        precio(saco, makro, "2026-11-20", "10.00");     // último pagado: 1 EUR/KG
        precio(articulo(huevo, "Caja", 30, "1", "UNID"), makro, "2026-11-20", "6.00"); // 0,20 EUR/huevo

        int tortilla = crear("/api/elaboraciones", """
                {"nombre": "Tortilla%s", "idTipoIvaVenta": 2, "precioVenta": 2.20, "racionesPorLote": 8}"""
                .formatted(sufijo));
        String ingredientes = "/api/elaboraciones/" + tortilla + "/ingredientes";
        // Pelar y freír: se pierde un 20 % de la patata EN ESTA RECETA (el producto tiene merma 0)
        crear(ingredientes, "{\"idProducto\": " + patata + ", \"cantidad\": 1, \"unidadMedida\": \"KG\", \"mermaPorcentaje\": 20}");
        crear(ingredientes, "{\"idProducto\": " + huevo + ", \"cantidad\": 6, \"unidadMedida\": \"UNID\"}");

        mvc.perform(get("/api/elaboraciones/" + tortilla + "/escandallo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingredientes[0].nombreProveedor").value("Makro"))
                .andExpect(jsonPath("$.ingredientes[0].costePorUnidadBase").value(1.00))
                .andExpect(jsonPath("$.ingredientes[0].mermaPorcentaje").value(20))
                .andExpect(jsonPath("$.ingredientes[0].mermaPropia").value(true))
                .andExpect(jsonPath("$.ingredientes[0].coste").value(1.25))          // 1 KG / 0,8 útil x 1 EUR
                .andExpect(jsonPath("$.ingredientes[1].mermaPropia").value(false))
                .andExpect(jsonPath("$.ingredientes[1].coste").value(1.20))          // 6 x 0,20
                .andExpect(jsonPath("$.costeLote").value(2.45))
                .andExpect(jsonPath("$.racionesPorLote").value(8))
                .andExpect(jsonPath("$.costeTotal").value(0.31))                     // 2,45 / 8 = 0,3063
                .andExpect(jsonPath("$.margen").value(1.89))                         // 2,20 - 0,3063
                .andExpect(jsonPath("$.foodCost").value(13.92));                     // 0,3063 / 2,20

        // Un cliente que no conoce racionesPorLote (el frontend actual) no lo borra al editar
        mvc.perform(put("/api/elaboraciones/" + tortilla).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Tortilla" + sufijo + "\", \"idTipoIvaVenta\": 2, \"precioVenta\": 2.50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.racionesPorLote").value(8));

        // Merma de receta fuera de rango -> 400 con el campo
        postJson(ingredientes, "{\"idProducto\": " + patata + ", \"cantidad\": 1, \"unidadMedida\": \"KG\", \"mermaPorcentaje\": 100}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("mermaPorcentaje"));
    }

    @Test
    void ingredienteSinPrecioMarcaElEscandalloComoIncompleto() throws Exception {
        int aceite = crear("/api/productos", "{\"nombre\": \"Aceite\", \"idTipoIva\": 1}");
        int tosta = crear("/api/elaboraciones", "{\"nombre\": \"Tosta" + sufijo + "\", \"idTipoIvaVenta\": 2}");
        crear("/api/elaboraciones/" + tosta + "/ingredientes",
                "{\"idProducto\": " + aceite + ", \"cantidad\": 5, \"unidadMedida\": \"ML\"}");

        mvc.perform(get("/api/elaboraciones/" + tosta + "/escandallo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completo").value(false))
                .andExpect(jsonPath("$.ingredientes[0].tienePrecio").value(false))
                .andExpect(jsonPath("$.ingredientes[0].coste").doesNotExist())
                // Sin precio de carta ni objetivo: esos campos no se calculan
                .andExpect(jsonPath("$.margen").doesNotExist())
                .andExpect(jsonPath("$.precioSugerido").doesNotExist());
    }

    @Test
    void erroresDeLaApi() throws Exception {
        int producto = crear("/api/productos", "{\"nombre\": \"Queso\", \"idTipoIva\": 1}");
        String nombre = "Pintxo de queso" + sufijo;
        int racion = crear("/api/elaboraciones", "{\"nombre\": \"" + nombre + "\", \"idTipoIvaVenta\": 2}");
        String url = "/api/elaboraciones/" + racion + "/ingredientes";
        String linea = "{\"idProducto\": " + producto + ", \"cantidad\": 20, \"unidadMedida\": \"G\"}";
        int idLinea = crear(url, linea);

        // Mismo producto dos veces -> 409
        postJson(url, linea).andExpect(status().isConflict());
        // Nombre de elaboración repetido (sin distinguir mayúsculas) -> 409
        postJson("/api/elaboraciones", "{\"nombre\": \"" + nombre.toUpperCase() + "\", \"idTipoIvaVenta\": 2}")
                .andExpect(status().isConflict());
        // Food cost objetivo 0 -> 400 (dividiría por cero)
        mvc.perform(put("/api/elaboraciones/" + racion).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"" + nombre + "\", \"idTipoIvaVenta\": 2, \"foodCostObjetivo\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("foodCostObjetivo"));
        // Producto inexistente en el cuerpo -> 400
        postJson(url, "{\"idProducto\": 999999, \"cantidad\": 1, \"unidadMedida\": \"G\"}")
                .andExpect(status().isBadRequest());
        // Borrar línea desde otra elaboración -> 404; desde la suya -> 204
        mvc.perform(delete("/api/elaboraciones/999999/ingredientes/" + idLinea)).andExpect(status().isNotFound());
        mvc.perform(delete(url + "/" + idLinea)).andExpect(status().isNoContent());
        // Escandallo de elaboración inexistente -> 404
        mvc.perform(get("/api/elaboraciones/999999/escandallo")).andExpect(status().isNotFound());
    }

    // ---------- utilidades ----------

    private int articulo(int producto, String formato, int unidades, String contenido, String unidad) throws Exception {
        return crear("/api/articulos", """
                {"idProducto": %d, "formato": "%s", "unidadesPorFormato": %d,
                 "contenidoPorUnidad": %s, "unidadMedida": "%s"}""".formatted(producto, formato, unidades, contenido, unidad));
    }

    private void precio(int articulo, int proveedor, String importe) throws Exception {
        precio(articulo, proveedor, "2026-11-20", importe);
    }

    private void precio(int articulo, int proveedor, String fecha, String importe) throws Exception {
        crear("/api/precios", """
                {"idArticulo": %d, "idProveedor": %d, "fecha": "%s", "importe": %s}"""
                .formatted(articulo, proveedor, fecha, importe));
    }

    private void merma(int producto, String porcentaje) throws Exception {
        mvc.perform(put("/api/productos/" + producto + "/merma").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mermaPorcentaje\": " + porcentaje + "}"))
                .andExpect(status().isOk());
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private int crear(String url, String json) throws Exception {
        String body = postJson(url, json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
