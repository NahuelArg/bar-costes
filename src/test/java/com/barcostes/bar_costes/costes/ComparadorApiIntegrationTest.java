package com.barcostes.bar_costes.costes;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
 * Test de integración del comparador: recorre el camino completo
 * HTTP -> controlador -> servicio -> consulta JPQL -> PostgreSQL -> JSON.
 *
 * Los tests unitarios (CalculadoraCostesTest) ya prueban la aritmética; aquí
 * comprobamos lo que solo se ve con todo conectado: la consulta, la agrupación
 * por (articulo, proveedor), el filtro de fechas, el orden y la marca "masBarato".
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ComparadorApiIntegrationTest {

    /*
     * @TestBean sustituye el bean "clock" de la aplicación por el que devuelve el
     * método estático del mismo nombre. Así "hoy" es SIEMPRE 2026-12-01 en este test,
     * y el resultado no cambia según el día en que se ejecute (test determinista).
     */
    @TestBean
    private Clock clock;

    static Clock clock() {
        ZoneId madrid = ZoneId.of("Europe/Madrid");
        return Clock.fixed(LocalDate.parse("2026-12-01").atStartOfDay(madrid).toInstant(), madrid);
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void comparaPreciosVigentesYMarcaElMasBaratoPorUnidadBase() throws Exception {
        // ---------- Arrange ----------
        // idTipoIva 2 = 10 % (orden de inserción en V2__datos_iva.sql: 4, 10, 21)
        int producto = crear("/api/productos", """
                {"nombre": "Harina", "idTipoIva": 2}""");
        int p1 = crear("/api/proveedores", """
                {"nombre": "Mayorista A", "tipo": "MAYORISTA"}""");
        int p2 = crear("/api/proveedores", """
                {"nombre": "Super B", "tipo": "SUPERMERCADO"}""");

        int caja8x1kg = articulo(producto, "Caja", 8, "1", "KG");
        int bolsa500g = articulo(producto, "Bolsa", 1, "500", "G");
        // Desde V6 un producto no mezcla magnitudes: un "Pack 6 UNID" de harina daría 400.

        // Historial caja/p1: el vigente a 01/12 es el de 20/11 (24,00); el de 15/12 es futuro.
        precio(caja8x1kg, p1, "2026-11-01", "30.00");
        precio(caja8x1kg, p1, "2026-11-20", "24.00"); // 24 / 8 KG = 3.00 EUR/KG
        precio(caja8x1kg, p1, "2026-12-15", "20.00");
        precio(caja8x1kg, p2, "2026-11-25", "26.00"); // 26 / 8 KG = 3.25 EUR/KG
        precio(bolsa500g, p1, "2026-12-01", "1.40");  // 1.40 / 0.5 KG = 2.80 EUR/KG (vigente hoy mismo)
        precio(bolsa500g, p2, "2026-12-05", "1.00");  // solo precio futuro -> no aparece

        // ---------- Act + Assert ----------
        mvc.perform(get("/api/productos/" + producto + "/comparador"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombreProducto").value("Harina"))
                .andExpect(jsonPath("$.fechaReferencia").value("2026-12-01"))
                .andExpect(jsonPath("$.filas", hasSize(3)))
                // Fila 0: la más barata en KG
                .andExpect(jsonPath("$.filas[0].idArticulo").value(bolsa500g))
                .andExpect(jsonPath("$.filas[0].unidadBase").value("KG"))
                .andExpect(jsonPath("$.filas[0].costePorUnidadBase").value(2.55))         // 1.40 / 1.10 / 0.5
                .andExpect(jsonPath("$.filas[0].costePorUnidadBaseConIva").value(2.80))   // importe ya con IVA
                .andExpect(jsonPath("$.filas[0].masBarato").value(true))
                // Fila 1: caja en p1 con el precio vigente (no el antiguo ni el futuro)
                .andExpect(jsonPath("$.filas[1].idArticulo").value(caja8x1kg))
                .andExpect(jsonPath("$.filas[1].idProveedor").value(p1))
                .andExpect(jsonPath("$.filas[1].fechaPrecio").value("2026-11-20"))
                .andExpect(jsonPath("$.filas[1].importe").value(24.00))
                .andExpect(jsonPath("$.filas[1].costePorUnidadBase").value(2.73))
                .andExpect(jsonPath("$.filas[1].costePorUnidadBaseConIva").value(3.00))
                .andExpect(jsonPath("$.filas[1].masBarato").value(false))
                // Fila 2: caja en p2
                .andExpect(jsonPath("$.filas[2].idProveedor").value(p2))
                .andExpect(jsonPath("$.filas[2].costePorUnidadBaseConIva").value(3.25))
                .andExpect(jsonPath("$.filas[2].masBarato").value(false));
    }

    /**
     * Catálogo: un solo precio por producto, el ÚLTIMO pagado, aunque haya varios
     * proveedores y formatos y aunque otro sea más barato. Los futuros no cuentan.
     */
    @Test
    void ultimosPreciosDaElMasRecienteDeCadaProducto() throws Exception {
        int harina = crear("/api/productos", """
                {"nombre": "Harina", "idTipoIva": 2}""");
        int aceite = crear("/api/productos", """
                {"nombre": "Aceite", "idTipoIva": 2}""");
        int sinPrecio = crear("/api/productos", """
                {"nombre": "Sal", "idTipoIva": 2}""");
        int p1 = crear("/api/proveedores", """
                {"nombre": "Mayorista A", "tipo": "MAYORISTA"}""");
        int p2 = crear("/api/proveedores", """
                {"nombre": "Super B", "tipo": "SUPERMERCADO"}""");

        int caja = articulo(harina, "Caja", 8, "1", "KG");
        int bolsa = articulo(harina, "Bolsa", 1, "500", "G");
        precio(bolsa, p2, "2026-11-10", "1.00");  // más barato, pero más antiguo
        precio(caja, p2, "2026-11-20", "26.00");
        precio(caja, p1, "2026-11-20", "24.00");  // mismo día: gana el último apuntado
        precio(caja, p2, "2026-12-15", "20.00");  // futuro: no cuenta
        precio(articulo(aceite, "Garrafa", 1, "5", "L"), p2, "2026-12-01", "20.00"); // hoy sí cuenta

        String deHarina = "$[?(@.idProducto == " + harina + ")]";
        String deAceite = "$[?(@.idProducto == " + aceite + ")]";
        mvc.perform(get("/api/productos/ultimos-precios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(deHarina, hasSize(1)))
                .andExpect(jsonPath(deHarina + ".nombreProveedor").value("Mayorista A"))
                .andExpect(jsonPath(deHarina + ".fecha").value("2026-11-20"))
                .andExpect(jsonPath(deHarina + ".importe").value(24.00))
                .andExpect(jsonPath(deHarina + ".formato").value("Caja"))
                .andExpect(jsonPath(deHarina + ".unidadBase").value("KG"))
                .andExpect(jsonPath(deHarina + ".costePorUnidadBaseConIva").value(3.00))
                .andExpect(jsonPath(deAceite + ".importe").value(20.00))
                .andExpect(jsonPath(deAceite + ".costePorUnidadBaseConIva").value(4.00))
                .andExpect(jsonPath("$[?(@.idProducto == " + sinPrecio + ")]", hasSize(0)));
    }

    /**
     * Caso real: barril de 50 L de cerveza tirada a 110 EUR, merma estimada 8 %,
     * caña de 50 cl y zurito de 35 cl.
     */
    @Test
    void barrilDeCervezaTiradaCalculaCanasZuritosYMerma() throws Exception {
        int producto = crear("/api/productos", """
                {"nombre": "Cerveza tirada", "idTipoIva": 3}""");   // IVA 21 %
        int proveedor = crear("/api/proveedores", """
                {"nombre": "Distribuidora", "tipo": "MAYORISTA"}""");
        int barril = articulo(producto, "Barril", 1, "50", "L");
        precio(barril, proveedor, "2026-11-30", "110.00");

        mvc.perform(put("/api/productos/" + producto + "/merma")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mermaPorcentaje\": 8}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mermaPorcentaje").value(8));
        crear("/api/productos/" + producto + "/raciones", """
                {"nombre": "Zurito", "cantidad": 350, "unidadMedida": "ML"}""");
        crear("/api/productos/" + producto + "/raciones", """
                {"nombre": "Caña", "cantidad": 500, "unidadMedida": "ML"}""");

        mvc.perform(get("/api/productos/" + producto + "/comparador"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mermaPorcentaje").value(8))
                .andExpect(jsonPath("$.filas[0].costePorUnidadBaseConIva").value(2.20))
                .andExpect(jsonPath("$.filas[0].cantidadFormato").value(50))
                .andExpect(jsonPath("$.filas[0].cantidadMermada").value(4))
                // Ordenadas de mayor a menor: la caña primero
                .andExpect(jsonPath("$.filas[0].raciones[0].nombre").value("Caña"))
                .andExpect(jsonPath("$.filas[0].raciones[0].racionesPorFormato").value(92))
                .andExpect(jsonPath("$.filas[0].raciones[0].costePorRacion").value(0.99))        // sin IVA
                .andExpect(jsonPath("$.filas[0].raciones[0].costePorRacionConIva").value(1.20))  // 110 * 0.5 / 46
                .andExpect(jsonPath("$.filas[0].raciones[1].nombre").value("Zurito"))
                .andExpect(jsonPath("$.filas[0].raciones[1].racionesPorFormato").value(131))
                .andExpect(jsonPath("$.filas[0].raciones[1].costePorRacion").value(0.69))
                .andExpect(jsonPath("$.filas[0].raciones[1].costePorRacionConIva").value(0.84));
    }

    @Test
    void racionesValidanDuplicadosBorradoYMerma() throws Exception {
        int producto = crear("/api/productos", """
                {"nombre": "Vino", "idTipoIva": 3}""");
        String url = "/api/productos/" + producto + "/raciones";
        int copa = crear(url, """
                {"nombre": "Copa", "cantidad": 150, "unidadMedida": "ML"}""");

        // Mismo nombre (sin distinguir mayúsculas) -> 409
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"copa\", \"cantidad\": 100, \"unidadMedida\": \"ML\"}"))
                .andExpect(status().isConflict());

        // Merma del 100 % -> 400 (dejaría el coste por ración en una división por cero)
        mvc.perform(put("/api/productos/" + producto + "/merma")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"mermaPorcentaje\": 100}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores[0].campo").value("mermaPorcentaje"));

        // Borrar la ración desde OTRO producto -> 404 (no se puede borrar lo ajeno)
        mvc.perform(delete("/api/productos/999999/raciones/" + copa)).andExpect(status().isNotFound());

        // Borrado correcto -> 204 y desaparece del listado
        mvc.perform(delete(url + "/" + copa)).andExpect(status().isNoContent());
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void productoSinPreciosDevuelveFilasVacias() throws Exception {
        int producto = crear("/api/productos", """
                {"nombre": "Sin precios", "idTipoIva": 3}""");

        mvc.perform(get("/api/productos/" + producto + "/comparador"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.filas", hasSize(0)));
    }

    @Test
    void productoInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/api/productos/999999/comparador"))
                .andExpect(status().isNotFound());
    }

    // ---------- utilidades ----------

    private int articulo(int producto, String formato, int unidades, String contenido, String unidad)
            throws Exception {
        return crear("/api/articulos", """
                {"idProducto": %d, "formato": "%s", "unidadesPorFormato": %d,
                 "contenidoPorUnidad": %s, "unidadMedida": "%s"}"""
                .formatted(producto, formato, unidades, contenido, unidad));
    }

    private void precio(int articulo, int proveedor, String fecha, String importe) throws Exception {
        crear("/api/precios", """
                {"idArticulo": %d, "idProveedor": %d, "fecha": "%s", "importe": %s}"""
                .formatted(articulo, proveedor, fecha, importe));
    }

    private int crear(String url, String json) throws Exception {
        ResultActions r = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
