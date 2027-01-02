package com.barcostes.bar_costes.lectura;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.barcostes.bar_costes.comun.ServicioNoDisponibleException;
import com.jayway.jsonpath.JsonPath;

import tools.jackson.databind.json.JsonMapper;

/**
 * Lectura de tickets sin llamar a la IA de verdad: @TestBean sustituye el lector de
 * Claude por uno FALSO que devuelve siempre lo mismo (test double). Así el test es
 * rápido, gratis, determinista y funciona sin internet. Lo que se prueba es NUESTRA
 * lógica: validar lo que dice la IA, calcular el IVA y guardar al confirmar.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LecturaApiIntegrationTest {

    /** Último catálogo que "vio" la IA falsa, para comprobar que se le envía. */
    static final AtomicReference<String> catalogoRecibido = new AtomicReference<>();

    /** Nombre de proveedor que "leerá" la IA falsa (cada test lo ajusta). */
    static final AtomicReference<String> proveedorQueLee = new AtomicReference<>("No existe ningún proveedor así");

    @TestBean
    private LectorDocumentos lector;

    /** Respuesta inventada, inspirada en un albarán real de Makro. */
    static LectorDocumentos lector() {
        return (contenido, tipo, catalogo) -> {
            catalogoRecibido.set(catalogo);
            return new LecturaIa(proveedorQueLee.get(), 999999, "2026-11-23", " F-77 ", List.of(
                    // Ginebra 70 cl a 10,99 sin IVA, 21 %: no existe en el catálogo
                    new LecturaIa.LineaIa("GINEBRA BOMBAY SAPPHIRE 70CL", "Botella", 1, 700, "ML",
                            10.99, 21, -1, -1, "Ginebra Bombay Sapphire", "LICORES", "", 6),
                    // Queso al peso: precio por kilo; la IA "inventa" un id que no existe
                    new LecturaIa.LineaIa("QSO CHEDDAR BARRA MC", "Kilo", 1, 1, "KG",
                            7.94, 4, 888888, 777777, "Queso cheddar", "INVENTADA", "", 3.5564),
                    // Sin tamaño en la descripción: contenido 0 y unidad vacía
                    new LecturaIa.LineaIa("MARTINI ROJO", "Botella", 1, 0, "",
                            7.75, 21, -1, -1, "Martini rojo", "LICORES", "No aparece el tamaño de la botella", 0)));
        };
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JsonMapper jsonMapper;

    private final String sufijo = " " + UUID.randomUUID().toString().substring(0, 8);

    private static MockMultipartFile foto() {
        return new MockMultipartFile("archivo", "ticket.jpg", "image/jpeg", new byte[] {1, 2, 3});
    }

    @Test
    void leerValidaLoQueDevuelveLaIaYCalculaElImporteConIva() throws Exception {
        crear("/api/proveedores", "{\"nombre\": \"Proveedor visible" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        proveedorQueLee.set("Makro que no existe" + sufijo);

        mvc.perform(multipart("/api/lecturas").file(foto()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proveedorLeido").value("Makro que no existe" + sufijo))
                .andExpect(jsonPath("$.idProveedor").doesNotExist())      // id 999999 inventado -> descartado
                .andExpect(jsonPath("$.fecha").value("2026-11-23"))
                .andExpect(jsonPath("$.numeroDocumento").value("F-77"))
                .andExpect(jsonPath("$.lineas", hasSize(3)))
                .andExpect(jsonPath("$.lineas[0].cantidad").value(6))
                .andExpect(jsonPath("$.lineas[1].cantidad").value(3.556))         // kilos, 3 decimales
                .andExpect(jsonPath("$.lineas[2].cantidad").doesNotExist())       // ilegible: la pone la persona
                // 10,99 + 21 % = 13,2979 -> 13,30
                .andExpect(jsonPath("$.lineas[0].importeConIva").value(13.30))
                .andExpect(jsonPath("$.lineas[0].contenidoPorUnidad").value(700))
                .andExpect(jsonPath("$.lineas[0].unidadMedida").value("ML"))
                .andExpect(jsonPath("$.lineas[0].idTipoIva").value(3))
                .andExpect(jsonPath("$.lineas[0].categoria").value("LICORES"))
                .andExpect(jsonPath("$.lineas[1].categoria").value("OTROS"))   // categoría inventada -> OTROS
                // 7,94 + 4 % = 8,2576 -> 8,26; ids inventados -> descartados
                .andExpect(jsonPath("$.lineas[1].importeConIva").value(8.26))
                .andExpect(jsonPath("$.lineas[1].idArticulo").doesNotExist())
                .andExpect(jsonPath("$.lineas[1].idProducto").doesNotExist())
                // Sin tamaño: null para que la persona lo complete
                .andExpect(jsonPath("$.lineas[2].contenidoPorUnidad").doesNotExist())
                .andExpect(jsonPath("$.lineas[2].unidadMedida").doesNotExist())
                .andExpect(jsonPath("$.lineas[2].dudas").value("No aparece el tamaño de la botella"));

        // La IA recibió el catálogo actual para poder reconocer lo existente
        assertThat(catalogoRecibido.get()).contains("PROVEEDORES").contains("Proveedor visible" + sufijo);
    }

    @Test
    void siLaIaNoReconoceElProveedorSeBuscaPorNombre() throws Exception {
        // Dos proveedores con el mismo nombre (como los "Makro" duplicados): se elige el más antiguo
        int primero = crear("/api/proveedores", "{\"nombre\": \"Distribuidora" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        crear("/api/proveedores", "{\"nombre\": \"Distribuidora" + sufijo + "\", \"tipo\": \"MAYORISTA\"}");
        proveedorQueLee.set("  DISTRIBUIDORA" + sufijo.toUpperCase() + " ");   // otra forma de escribirlo

        mvc.perform(multipart("/api/lecturas").file(foto()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idProveedor").value(primero));
    }

    @Test
    void archivosNoValidosDan400() throws Exception {
        mvc.perform(multipart("/api/lecturas")
                        .file(new MockMultipartFile("archivo", "notas.txt", "text/plain", new byte[] {1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Formato no admitido")));
        mvc.perform(multipart("/api/lecturas")
                        .file(new MockMultipartFile("archivo", "vacio.jpg", "image/jpeg", new byte[0])))
                .andExpect(status().isBadRequest());
    }

    @Test
    void confirmarCreaLoNuevoReutilizaLoExistenteYNoDuplicaPrecios() throws Exception {
        String nombreProveedor = "Makro" + sufijo;
        int productoExistente = crear("/api/productos", "{\"nombre\": \"Vermut" + sufijo + "\", \"idTipoIva\": 3}");
        int articuloExistente = crear("/api/articulos", """
                {"idProducto": %d, "formato": "Botella", "unidadesPorFormato": 1,
                 "contenidoPorUnidad": 1, "unidadMedida": "L"}""".formatted(productoExistente));

        String cuerpo = """
                {"proveedor": {"nombreNuevo": "%s", "tipoNuevo": "MAYORISTA"},
                 "fecha": "2026-11-23",
                 "lineas": [
                   {"idArticulo": %d, "cantidad": 1, "importe": 8.70},
                   {"nuevoFormato": {"nombreProductoNuevo": "Ginebra%s", "idTipoIva": 3, "categoria": "LICORES", "envase": "Botella",
                                     "unidadesPorFormato": 1, "contenidoPorUnidad": 700, "unidadMedida": "ML"},
                    "cantidad": 2, "importe": 13.30},
                   {"nuevoFormato": {"idProducto": %d, "envase": "Garrafa",
                                     "unidadesPorFormato": 1, "contenidoPorUnidad": 3, "unidadMedida": "L"},
                    "cantidad": 1, "importe": 23.91}
                 ]}""".formatted(nombreProveedor, articuloExistente, sufijo, productoExistente);

        mvc.perform(post("/api/lecturas/confirmar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preciosNuevos").value(3))
                .andExpect(jsonPath("$.preciosActualizados").value(0))
                .andExpect(jsonPath("$.formatosCreados").value(2))
                .andExpect(jsonPath("$.productosCreados").value(1))
                .andExpect(jsonPath("$.proveedorCreado").value(true));

        // Subir el mismo ticket otra vez (con otro importe): no duplica nada, actualiza.
        String repetido = cuerpo.replace("8.70", "8.90").replace("\"nombreNuevo\": \"Makro", "\"nombreNuevo\": \"MAKRO");
        mvc.perform(post("/api/lecturas/confirmar").contentType(MediaType.APPLICATION_JSON).content(repetido))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proveedorCreado").value(false))   // "MAKRO..." = "Makro...": reutilizado
                .andExpect(jsonPath("$.productosCreados").value(0))       // "Ginebra..." ya existe: reutilizado
                .andExpect(jsonPath("$.preciosActualizados").value(1))   // el del vermut, mismo día
                .andExpect(jsonPath("$.preciosNuevos").value(2));        // formatos nuevos -> precios nuevos

        mvc.perform(get("/api/precios").param("idArticulo", "" + articuloExistente))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].importe").value(8.90));
    }

    /*
     * NOT_SUPPORTED: este test se ejecuta SIN la transacción del test. Si no, la
     * transacción del servicio se uniría a la del test (propagación REQUIRED) y el
     * rollback no se vería hasta el final. Así se comprueba como en producción, donde
     * cada petición HTTP tiene su propia transacción.
     */
    @Test
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    void confirmarConUnaLineaIncompletaNoGuardaNada() throws Exception {
        String cuerpo = """
                {"proveedor": {"nombreNuevo": "Nadie%s", "tipoNuevo": "MAYORISTA"}, "fecha": "2026-11-23",
                 "lineas": [ {"cantidad": 1, "importe": 5} ]}""".formatted(sufijo);
        mvc.perform(post("/api/lecturas/confirmar").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("lineas[0]"));
        // Todo o nada: el proveedor tampoco se ha creado
        String lista = mvc.perform(get("/api/proveedores")).andReturn().getResponse().getContentAsString();
        assertThat(lista).doesNotContain("Nadie" + sufijo);
    }

    @Test
    void sinClaveDeApiElLectorRealResponde503ConMensajeClaro() {
        ClaudeLectorDocumentos real = new ClaudeLectorDocumentos("", "claude-opus-5-5", jsonMapper);
        assertThatThrownBy(() -> real.leer(new byte[] {1}, "image/jpeg", ""))
                .isInstanceOf(ServicioNoDisponibleException.class)
                .hasMessageContaining("ANTHROPIC_API_KEY");
    }

    private int crear(String url, String json) throws Exception {
        String r = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(r, "$.id");
    }
}
