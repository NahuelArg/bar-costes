package com.barcostes.bar_costes.catalogo;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.containsString;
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
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * GET por id, PUT y DELETE de todo el catálogo, con las reglas de borrado:
 * no se borra nada que tenga datos dependientes (409), salvo raciones e ingredientes,
 * que se van con su producto o receta.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CrudApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private final String sufijo = " " + UUID.randomUUID().toString().substring(0, 8);

    @Test
    void productoGetPutDeleteYSusRaciones() throws Exception {
        int id = crear("/api/productos", "{\"nombre\": \"Vino\", \"idTipoIva\": 3}");
        crear("/api/productos/" + id + "/raciones", "{\"nombre\": \"Copa\", \"cantidad\": 150, \"unidadMedida\": \"ML\"}");

        mvc.perform(get("/api/productos/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Vino"));
        // Sin categoría -> OTROS (compatibilidad con clientes antiguos)
        mvc.perform(get("/api/productos/" + id)).andExpect(jsonPath("$.categoria").value("OTROS"));
        json(put("/api/productos/" + id), "{\"nombre\": \"Vino tinto\", \"idTipoIva\": 2, \"categoria\": \"VINOS\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoria").value("VINOS"))
                .andExpect(jsonPath("$.nombre").value("Vino tinto"))
                .andExpect(jsonPath("$.ivaPorcentaje").value(10));
        // Sus raciones se borran con él -> 204 y desaparece
        mvc.perform(delete("/api/productos/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/productos/" + id)).andExpect(status().isNotFound());
        mvc.perform(delete("/api/productos/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void noSeBorraLoQueTieneDependientes() throws Exception {
        int producto = crear("/api/productos", "{\"nombre\": \"Café\", \"idTipoIva\": 1}");
        int proveedor = crear("/api/proveedores", "{\"nombre\": \"Makro\", \"tipo\": \"MAYORISTA\"}");
        int articulo = crear("/api/articulos", """
                {"idProducto": %d, "formato": "Bolsa", "unidadesPorFormato": 1,
                 "contenidoPorUnidad": 1, "unidadMedida": "KG"}""".formatted(producto));
        int precio = crear("/api/precios", """
                {"idArticulo": %d, "idProveedor": %d, "fecha": "2026-11-01", "importe": 14.00}"""
                .formatted(articulo, proveedor));

        // Un proveedor con precios NO se borra: es el historial de lo que se le ha pagado.
        mvc.perform(delete("/api/proveedores/" + proveedor)).andExpect(status().isConflict());

        // Borrar un formato borra también sus precios (antes daba 409)
        mvc.perform(delete("/api/articulos/" + articulo)).andExpect(status().isNoContent());
        mvc.perform(get("/api/precios/" + precio)).andExpect(status().isNotFound());
        mvc.perform(get("/api/articulos/" + articulo)).andExpect(status().isNotFound());

        // Sin precios, el proveedor ya se puede borrar
        mvc.perform(delete("/api/productos/" + producto)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/proveedores/" + proveedor)).andExpect(status().isNoContent());
    }

    @Test
    void borrarUnProductoBorraSusFormatosYPrecios() throws Exception {
        int producto = crear("/api/productos", "{\"nombre\": \"Bobina" + sufijo + "\", \"idTipoIva\": 1}");
        int proveedor = crear("/api/proveedores", "{\"nombre\": \"Makro" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        int articulo = crear("/api/articulos", """
                {"idProducto": %d, "formato": "Pack", "unidadesPorFormato": 6,
                 "contenidoPorUnidad": 106, "unidadMedida": "M"}""".formatted(producto));
        int precio = crear("/api/precios", """
                {"idArticulo": %d, "idProveedor": %d, "fecha": "2026-12-19", "importe": 22.32}"""
                .formatted(articulo, proveedor));

        mvc.perform(delete("/api/productos/" + producto)).andExpect(status().isNoContent());

        mvc.perform(get("/api/productos/" + producto)).andExpect(status().isNotFound());
        mvc.perform(get("/api/articulos/" + articulo)).andExpect(status().isNotFound());
        mvc.perform(get("/api/precios/" + precio)).andExpect(status().isNotFound());
        // El proveedor no se toca: puede tener precios de otros productos
        mvc.perform(get("/api/proveedores/" + proveedor)).andExpect(status().isOk());
    }

    @Test
    void productoUsadoEnUnaRecetaNoSeBorra() throws Exception {
        int producto = crear("/api/productos", "{\"nombre\": \"Anchoa\", \"idTipoIva\": 2}");
        int receta = crear("/api/elaboraciones", "{\"nombre\": \"Gilda" + sufijo + "\", \"idTipoIvaVenta\": 2}");
        crear("/api/elaboraciones/" + receta + "/ingredientes",
                "{\"idProducto\": " + producto + ", \"cantidad\": 1, \"unidadMedida\": \"UNID\"}");

        mvc.perform(delete("/api/productos/" + producto)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("receta")));

        // Borrar la receta (y con ella sus ingredientes) libera el producto
        mvc.perform(get("/api/elaboraciones/" + receta)).andExpect(status().isOk());
        mvc.perform(delete("/api/elaboraciones/" + receta)).andExpect(status().isNoContent());
        mvc.perform(get("/api/elaboraciones/" + receta + "/escandallo")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/productos/" + producto)).andExpect(status().isNoContent());
    }

    @Test
    void preciosListarFiltrarEditarYBorrar() throws Exception {
        int producto = crear("/api/productos", "{\"nombre\": \"Leche\", \"idTipoIva\": 1}");
        int p1 = crear("/api/proveedores", "{\"nombre\": \"A\", \"tipo\": \"MAYORISTA\"}");
        int p2 = crear("/api/proveedores", "{\"nombre\": \"B\", \"tipo\": \"SUPERMERCADO\"}");
        int articulo = crear("/api/articulos", """
                {"idProducto": %d, "formato": "Brik", "unidadesPorFormato": 6,
                 "contenidoPorUnidad": 1, "unidadMedida": "L"}""".formatted(producto));
        String plantilla = "{\"idArticulo\": %d, \"idProveedor\": %d, \"fecha\": \"%s\", \"importe\": %s}";
        int viejo = crear("/api/precios", plantilla.formatted(articulo, p1, "2026-10-01", "5.40"));
        int nuevo = crear("/api/precios", plantilla.formatted(articulo, p1, "2026-11-01", "5.70"));
        crear("/api/precios", plantilla.formatted(articulo, p2, "2026-11-01", "6.00"));

        // Filtros opcionales: por artículo (3), por artículo + proveedor (2, más reciente primero)
        mvc.perform(get("/api/precios").param("idArticulo", "" + articulo))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/precios").param("idArticulo", "" + articulo).param("idProveedor", "" + p1))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(nuevo))
                .andExpect(jsonPath("$[1].id").value(viejo));

        // PUT: corregir importe -> 200; mover a una fecha que ya tiene precio -> 409
        json(put("/api/precios/" + viejo), plantilla.formatted(articulo, p1, "2026-10-01", "5.45"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.importe").value(5.45));
        json(put("/api/precios/" + viejo), plantilla.formatted(articulo, p1, "2026-11-01", "5.45"))
                .andExpect(status().isConflict());
        // PUT con datos no válidos -> 400 como en el POST
        json(put("/api/precios/" + viejo), plantilla.formatted(articulo, p1, "2026-10-01", "-1"))
                .andExpect(status().isBadRequest());

        mvc.perform(delete("/api/precios/" + viejo)).andExpect(status().isNoContent());
        mvc.perform(get("/api/precios/" + viejo)).andExpect(status().isNotFound());
    }

    @Test
    void proveedorYArticuloPut() throws Exception {
        int proveedor = crear("/api/proveedores", "{\"nombre\": \"Makro \", \"tipo\": \"MAYORISTA\"}");
        json(put("/api/proveedores/" + proveedor), "{\"nombre\": \"Makro Bilbao\", \"tipo\": \"MAYORISTA\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Makro Bilbao"));
        mvc.perform(get("/api/proveedores/" + proveedor)).andExpect(jsonPath("$.nombre").value("Makro Bilbao"));

        int producto = crear("/api/productos", "{\"nombre\": \"Agua\", \"idTipoIva\": 2}");
        int articulo = crear("/api/articulos", """
                {"idProducto": %d, "formato": "Botela", "unidadesPorFormato": 1,
                 "contenidoPorUnidad": 1.5, "unidadMedida": "L"}""".formatted(producto));
        json(put("/api/articulos/" + articulo), """
                {"idProducto": %d, "formato": "Botella", "unidadesPorFormato": 6,
                 "contenidoPorUnidad": 1.5, "unidadMedida": "L"}""".formatted(producto))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formato").value("Botella"))
                .andExpect(jsonPath("$.unidadesPorFormato").value(6));
        mvc.perform(put("/api/articulos/999999").contentType(MediaType.APPLICATION_JSON).content("""
                {"idProducto": %d, "formato": "X", "unidadesPorFormato": 1,
                 "contenidoPorUnidad": 1, "unidadMedida": "L"}""".formatted(producto)))
                .andExpect(status().isNotFound());
    }

    @Test
    void racionesGetPutYProtegidasEntreProductos() throws Exception {
        int jamon = crear("/api/productos", "{\"nombre\": \"Jamón\", \"idTipoIva\": 2}");
        int otro = crear("/api/productos", "{\"nombre\": \"Otro\", \"idTipoIva\": 2}");
        String url = "/api/productos/" + jamon + "/raciones";
        // Desde V6 todas las raciones de un producto van en la misma magnitud (aquí, peso)
        int loncha = crear(url, "{\"nombre\": \"loncha\", \"cantidad\": 0.01, \"unidadMedida\": \"KG\"}");
        crear(url, "{\"nombre\": \"Tapa\", \"cantidad\": 50, \"unidadMedida\": \"G\"}");

        mvc.perform(get(url + "/" + loncha)).andExpect(status().isOk())
                .andExpect(jsonPath("$.unidadMedida").value("KG"));
        // Corregir "loncha 0.01 KG" -> "Loncha 10 G"
        json(put(url + "/" + loncha), "{\"nombre\": \"Loncha\", \"cantidad\": 10, \"unidadMedida\": \"G\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Loncha"))
                .andExpect(jsonPath("$.cantidad").value(10))
                .andExpect(jsonPath("$.unidadMedida").value("G"));
        // Renombrar a un nombre que ya usa otra ración -> 409
        json(put(url + "/" + loncha), "{\"nombre\": \"tapa\", \"cantidad\": 10, \"unidadMedida\": \"G\"}")
                .andExpect(status().isConflict());
        // Datos no válidos -> 400
        json(put(url + "/" + loncha), "{\"nombre\": \"Loncha\", \"cantidad\": 0, \"unidadMedida\": \"G\"}")
                .andExpect(status().isBadRequest());
        // Acceder a la ración desde OTRO producto -> 404 (IDOR)
        mvc.perform(get("/api/productos/" + otro + "/raciones/" + loncha)).andExpect(status().isNotFound());
        json(put("/api/productos/" + otro + "/raciones/" + loncha),
                "{\"nombre\": \"X\", \"cantidad\": 1, \"unidadMedida\": \"G\"}")
                .andExpect(status().isNotFound());
    }

    // ---------- utilidades ----------

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                               String body) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private int crear(String url, String body) throws Exception {
        String r = json(post(url), body).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }
}
