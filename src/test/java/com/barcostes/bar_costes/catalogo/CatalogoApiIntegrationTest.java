package com.barcostes.bar_costes.catalogo;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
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
 * Test de integración (integration test) de la API del catálogo.
 *
 * - @SpringBootTest arranca la aplicación completa contra la base de datos real
 *   configurada en application.properties (PostgreSQL en localhost:5433, igual que
 *   el test contextLoads existente). Así probamos también Flyway, JPA y las
 *   restricciones de la base de datos, no solo el código Java.
 * - @AutoConfigureMockMvc nos da MockMvc: simula peticiones HTTP sin abrir un puerto.
 * - @Transactional en la clase: cada test se ejecuta en una transacción que se
 *   deshace (rollback) al terminar, así los tests no dejan datos ni se pisan entre sí.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CatalogoApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    private int idArticulo;
    private int idProveedor;

    /** Patrón Arrange: antes de cada test creamos producto, proveedor y articulo vía API. */
    @BeforeEach
    void crearDatosBase() throws Exception {
        int idProducto = idCreado(postJson("/api/productos", """
                {"nombre": "Cerveza test", "idTipoIva": 3}"""));
        idProveedor = idCreado(postJson("/api/proveedores", """
                {"nombre": "Proveedor test", "tipo": "MAYORISTA"}"""));
        idArticulo = idCreado(postJson("/api/articulos", """
                {"idProducto": %d, "formato": "Caja", "unidadesPorFormato": 24,
                 "contenidoPorUnidad": 330, "unidadMedida": "ML"}""".formatted(idProducto)));
    }

    @Test
    void getArticuloPorIdIncluyeNombreDelProducto() throws Exception {
        mvc.perform(get("/api/articulos/" + idArticulo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreProducto").value("Cerveza test"))
                .andExpect(jsonPath("$.unidadMedida").value("ML"));

        mvc.perform(get("/api/articulos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(idArticulo)));
    }

    @Test
    void getArticuloInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/api/articulos/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Recurso no encontrado"));
    }

    @Test
    void altaDeArticuloConDatosNoValidosDevuelve400ConCampos() throws Exception {
        postJson("/api/articulos", """
                {"idProducto": 1, "formato": "", "unidadesPorFormato": 0,
                 "contenidoPorUnidad": -5, "unidadMedida": "ML"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[*].campo", hasItem("formato")))
                .andExpect(jsonPath("$.errores[*].campo", hasItem("unidadesPorFormato")))
                .andExpect(jsonPath("$.errores[*].campo", hasItem("contenidoPorUnidad")));
    }

    @Test
    void unidadDeMedidaDesconocidaDevuelve400() throws Exception {
        postJson("/api/articulos", """
                {"idProducto": 1, "formato": "Caja", "unidadesPorFormato": 1,
                 "contenidoPorUnidad": 1, "unidadMedida": "LITROS"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("unidadMedida"));
    }

    @Test
    void importeNegativoDevuelve400() throws Exception {
        postJson("/api/precios", precio("2026-12-01", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("importe"));
    }

    @Test
    void precioDuplicadoDevuelve409() throws Exception {
        postJson("/api/precios", precio("2026-12-01", "18.50"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.nombreProveedor").value("Proveedor test"));

        // Mismo (articulo, proveedor, fecha) con otro importe -> 409, no 500.
        postJson("/api/precios", precio("2026-12-01", "19.00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").exists());

        // Otra fecha para el mismo articulo y proveedor sí está permitida.
        postJson("/api/precios", precio("2026-12-02", "19.00"))
                .andExpect(status().isCreated());
    }

    @Test
    void referenciaInexistenteEnElCuerpoDevuelve400() throws Exception {
        postJson("/api/productos", """
                {"nombre": "X", "idTipoIva": 999}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("idTipoIva"));
    }

    // ---------- utilidades ----------

    private String precio(String fecha, String importe) {
        return """
                {"idArticulo": %d, "idProveedor": %d, "fecha": "%s", "importe": %s}"""
                .formatted(idArticulo, idProveedor, fecha, importe);
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    /** Comprueba que la respuesta es 201 y extrae el "id" del JSON. */
    private int idCreado(ResultActions resultado) throws Exception {
        String body = resultado.andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }
}
