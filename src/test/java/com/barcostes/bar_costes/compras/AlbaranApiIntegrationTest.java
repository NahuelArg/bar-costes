package com.barcostes.bar_costes.compras;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.lectura.LecturaIa;
import com.barcostes.bar_costes.lectura.LectorDocumentos;
import com.jayway.jsonpath.JsonPath;

/**
 * Flujo completo de compras: foto -> BORRADOR_IA -> corregir -> confirmar -> precios.
 * La IA es FALSA (@TestBean): devuelve siempre el mismo ticket, sin red ni coste.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AlbaranApiIntegrationTest {

    /** Proveedor y formato que "reconocerá" la IA falsa (cada test los crea antes de subir). */
    static final AtomicInteger proveedorQueLee = new AtomicInteger(-1);
    static final AtomicInteger articuloQueLee = new AtomicInteger(-1);

    @TestBean
    private LectorDocumentos lector;

    static LectorDocumentos lector() {
        return (contenido, tipo, catalogo) -> new LecturaIa("Makro", proveedorQueLee.get(), "2026-12-15", List.of(
                // Cerveza reconocida: 18,00 sin IVA + 21 % = 21,78 con IVA
                new LecturaIa.LineaIa("MAHOU 24X33", "Caja", 24, 330, "ML", 18.00, 21,
                        articuloQueLee.get(), -1, "Cerveza", "CERVEZAS", ""),
                // Formato desconocido: la IA propone darlo de alta
                new LecturaIa.LineaIa("GINEBRA BOMBAY 70CL", "Botella", 1, 700, "ML", 10.00, 21,
                        -1, -1, "Ginebra Bombay", "LICORES", "")));
    }

    @Autowired
    private MockMvc mvc;

    private final String sufijo = " " + UUID.randomUUID().toString().substring(0, 8);
    private int proveedor;
    private int productoCerveza;
    private int cerveza;
    private int ginebra;

    @BeforeEach
    void catalogo() throws Exception {
        proveedor = crear("/api/proveedores", "{\"nombre\": \"Makro" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        productoCerveza = crear("/api/productos", "{\"nombre\": \"Cerveza" + sufijo + "\", \"idTipoIva\": 3}");
        cerveza = crear("/api/articulos", articulo(productoCerveza, "Caja", 24, "330", "ML"));
        int pGinebra = crear("/api/productos", "{\"nombre\": \"Ginebra" + sufijo + "\", \"idTipoIva\": 3}");
        ginebra = crear("/api/articulos", articulo(pGinebra, "Botella", 1, "700", "ML"));
        proveedorQueLee.set(proveedor);
        articuloQueLee.set(cerveza);
    }

    @Test
    void subirGuardaUnBorradorConLoQueLeyoLaIa() throws Exception {
        mvc.perform(multipart("/api/albaranes").file(foto()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("BORRADOR_IA"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.idProveedor").value(proveedor))
                .andExpect(jsonPath("$.fecha").value("2026-12-15"))
                .andExpect(jsonPath("$.lineas", hasSize(2)))
                .andExpect(jsonPath("$.lineas[0].idArticulo").value(cerveza))
                .andExpect(jsonPath("$.lineas[0].importe").value(21.78))
                .andExpect(jsonPath("$.lineas[0].propuestaIa").doesNotExist())
                // Sin formato: guarda la propuesta de la IA para la revisión
                .andExpect(jsonPath("$.lineas[1].idArticulo").doesNotExist())
                .andExpect(jsonPath("$.lineas[1].propuestaIa.nombreProducto").value("Ginebra Bombay"))
                .andExpect(jsonPath("$.lineas[1].propuestaIa.contenidoPorUnidad").value(700));
    }

    @Test
    void unBorradorIncompletoNoSeConfirmaYDiceTodoLoQueFalta() throws Exception {
        int id = subir();
        mvc.perform(post("/api/albaranes/" + id + "/confirmar"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.problemas", hasSize(1)))
                .andExpect(jsonPath("$.problemas[0]").value(containsString("la línea 2")));
    }

    @Test
    void corregirExigeLaVersionQueSeLeyo() throws Exception {
        int id = subir();
        json(put("/api/albaranes/" + id), corregido(0, "3", "54.00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.lineas[1].idArticulo").value(ginebra))
                // la propuesta de la IA se conserva aunque el cliente no la envíe
                .andExpect(jsonPath("$.lineas[1].propuestaIa.nombreProducto").value("Ginebra Bombay"));

        // La otra pantalla aún tenía la versión 0: no pisa los cambios
        json(put("/api/albaranes/" + id), corregido(0, "1", "1.00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Modificado por otra pantalla"));
    }

    @Test
    void confirmarActualizaLosPreciosYSoloSePuedeUnaVez() throws Exception {
        int id = subir();
        json(put("/api/albaranes/" + id), corregido(0, "3", "54.00")).andExpect(status().isOk());

        mvc.perform(post("/api/albaranes/" + id + "/confirmar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CONFIRMADO"))
                .andExpect(jsonPath("$.preciosActualizados").value(2))
                .andExpect(jsonPath("$.confirmadoEn").exists());

        // 3 cajas por 54,00 -> 18,00 por caja, con fecha del albarán
        mvc.perform(get("/api/precios").param("idArticulo", "" + cerveza).param("idProveedor", "" + proveedor))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].importe").value(18.00))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-15"));

        // Doble clic: el segundo no hace nada y avisa
        mvc.perform(post("/api/albaranes/" + id + "/confirmar"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("ya está CONFIRMADO")));
        // Y uno confirmado ya no se corrige
        json(put("/api/albaranes/" + id), corregido(2, "1", "1.00")).andExpect(status().isConflict());
    }

    @Test
    void elMismoFormatoEnDosLineasUsaLaMediaPonderada() throws Exception {
        int id = subir();
        // 2 cajas a 40,00 + 1 caja a 23,00 = 63,00 / 3 = 21,00 por caja
        json(put("/api/albaranes/" + id), """
                {"version": 0, "idProveedor": %d, "fecha": "2026-12-15", "lineas": [
                  {"numeroLinea": 1, "descripcionOriginal": "MAHOU", "idArticulo": %d, "cantidad": 2, "importe": 40.00},
                  {"numeroLinea": 2, "descripcionOriginal": "MAHOU OFERTA", "idArticulo": %d, "cantidad": 1, "importe": 23.00}
                ]}""".formatted(proveedor, cerveza, cerveza)).andExpect(status().isOk());
        mvc.perform(post("/api/albaranes/" + id + "/confirmar"))
                .andExpect(jsonPath("$.preciosActualizados").value(1));
        mvc.perform(get("/api/precios").param("idArticulo", "" + cerveza))
                .andExpect(jsonPath("$[0].importe").value(21.00));
    }

    @Test
    void unAnuladoNoSeConfirma() throws Exception {
        int id = subir();
        mvc.perform(post("/api/albaranes/" + id + "/anular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("ANULADO"));
        mvc.perform(post("/api/albaranes/" + id + "/confirmar")).andExpect(status().isConflict());
    }

    @Test
    void erroresDeLaApi() throws Exception {
        int id = subir();
        // Formato que no existe -> 400 con el campo
        json(put("/api/albaranes/" + id), """
                {"version": 0, "lineas": [
                  {"numeroLinea": 1, "descripcionOriginal": "X", "idArticulo": 999999, "cantidad": 1, "importe": 1}
                ]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("lineas.idArticulo"));
        // Sin versión o con cantidad 0 -> 400 de validación
        json(put("/api/albaranes/" + id), """
                {"lineas": [{"numeroLinea": 1, "descripcionOriginal": "X", "cantidad": 0, "importe": 1}]}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores", hasSize(2)));
        mvc.perform(get("/api/albaranes/999999")).andExpect(status().isNotFound());
        mvc.perform(multipart("/api/albaranes").file(new MockMultipartFile("archivo", "x.txt", "text/plain", new byte[] {1})))
                .andExpect(status().isBadRequest());
    }

    @Test
    void elMismoDocumentoDelMismoProveedorNoSeCargaDosVeces() throws Exception {
        json(put("/api/albaranes/" + subir()), conNumero("A-1")).andExpect(status().isOk());
        json(put("/api/albaranes/" + subir()), conNumero("A-1")).andExpect(status().isConflict());
    }

    @Test
    void unFormatoQueApareceEnUnAlbaranNoSeBorra() throws Exception {
        subir();   // la línea 1 usa el formato de cerveza
        mvc.perform(delete("/api/articulos/" + cerveza))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("historial de compras")));
        mvc.perform(delete("/api/productos/" + productoCerveza))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("albarán")));
        // La ginebra no está en ningún albarán: se borra como antes
        mvc.perform(delete("/api/articulos/" + ginebra)).andExpect(status().isNoContent());
    }

    @Test
    void listarFiltraPorEstado() throws Exception {
        int id = subir();
        mvc.perform(get("/api/albaranes").param("estado", "BORRADOR_IA"))
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/api/albaranes").param("estado", "NO_EXISTE")).andExpect(status().isBadRequest());
    }

    // ---------- utilidades ----------

    private String corregido(int version, String cantidadCerveza, String importeCerveza) {
        return """
                {"version": %d, "idProveedor": %d, "numeroDocumento": "T-%s", "fecha": "2026-12-15",
                 "totalDocumento": 66.10, "lineas": [
                  {"numeroLinea": 1, "descripcionOriginal": "MAHOU 24X33", "idArticulo": %d,
                   "cantidad": %s, "importe": %s},
                  {"numeroLinea": 2, "descripcionOriginal": "GINEBRA BOMBAY 70CL", "idArticulo": %d,
                   "cantidad": 1, "importe": 12.10}
                ]}""".formatted(version, proveedor, sufijo.trim(), cerveza, cantidadCerveza, importeCerveza, ginebra);
    }

    private String conNumero(String numero) {
        return """
                {"version": 0, "idProveedor": %d, "numeroDocumento": "%s", "lineas": [
                  {"numeroLinea": 1, "descripcionOriginal": "MAHOU", "idArticulo": %d, "cantidad": 1, "importe": 1}
                ]}""".formatted(proveedor, numero, cerveza);
    }

    private int subir() throws Exception {
        String r = mvc.perform(multipart("/api/albaranes").file(foto()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }

    private static MockMultipartFile foto() {
        return new MockMultipartFile("archivo", "ticket.jpg", "image/jpeg", new byte[] {1, 2, 3});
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
