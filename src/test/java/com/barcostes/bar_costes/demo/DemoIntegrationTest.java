package com.barcostes.bar_costes.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.barcostes.bar_costes.lectura.LectorDocumentos;

/** La demo arranca como en Render (perfiles prod,demo) pero contra una BD propia en el PostgreSQL de los tests. */
@SpringBootTest(properties = { "server.servlet.session.cookie.secure=false",
        "DEMO_DB_PORT=5433", "DEMO_DB_PASSWORD=dev" })
@ActiveProfiles({ "prod", "demo" })
@AutoConfigureMockMvc
class DemoIntegrationTest {

    /** Crea la BD de la demo si falta (la de los tests, bar_costes, no se toca). */
    @DynamicPropertySource
    static void crearBaseDeDatos(DynamicPropertyRegistry registro) throws SQLException {
        try (Connection c = DriverManager.getConnection("jdbc:postgresql://localhost:5433/postgres", "postgres", "dev");
                Statement s = c.createStatement()) {
            var existe = s.executeQuery("SELECT 1 FROM pg_database WHERE datname = '" + DatosDemo.BASE_DE_DATOS + "'");
            if (!existe.next()) {
                s.execute("CREATE DATABASE " + DatosDemo.BASE_DE_DATOS);
            }
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DatosDemo datos;
    @Autowired
    private LectorDocumentos lector;

    @Test
    void reiniciarDeshaceLoQueEscribaUnVisitante() {
        int antes = contar("proveedor");
        jdbc.update("INSERT INTO proveedor (nombre, tipo) VALUES ('Escrito por un visitante', 'MAYORISTA')");

        datos.reiniciar();

        assertThat(contar("proveedor")).isEqualTo(antes).isEqualTo(3);
        assertThat(contar("tipo_iva")).isEqualTo(3);
    }

    /** Si una fila del script no encuentra su producto o formato, el JOIN la descarta en silencio. */
    @Test
    void elScriptNoPierdeFilas() {
        datos.reiniciar();
        assertThat(contar("producto")).isEqualTo(16);
        assertThat(contar("articulo")).isEqualTo(18);
        assertThat(contar("precio")).isEqualTo(29);
        assertThat(contar("racion")).isEqualTo(5);
        assertThat(contar("ingrediente")).isEqualTo(12);
        assertThat(contar("albaran_linea")).isEqualTo(5);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM precio WHERE id_albaran_linea IS NOT NULL", Integer.class))
                .isEqualTo(3);
    }

    @Test
    void seNiegaABorrarOtraBaseDeDatos() {
        assertThatIllegalStateException().isThrownBy(() -> DatosDemo.exigirBaseDeDemo("bar_costes_db"));
        assertThatIllegalStateException().isThrownBy(() -> DatosDemo.exigirBaseDeDemo("bar_costes"));
    }

    @Test
    void leerUnTicketNoUsaClaudeYReconoceElCatalogo() throws Exception {
        datos.reiniciar();
        assertThat(lector).isInstanceOf(LectorDocumentosDemo.class);

        mvc.perform(multipart("/api/lecturas")
                        .file(new MockMultipartFile("archivo", "t.png", "image/png", new byte[] { 1 }))
                        .with(user("demo")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idProveedor", notNullValue()))
                .andExpect(jsonPath("$.lineas", hasSize(5)))
                .andExpect(jsonPath("$.lineas[0].idArticulo", notNullValue()))
                .andExpect(jsonPath("$.lineas[1].idArticulo", notNullValue()))
                .andExpect(jsonPath("$.lineas[2].idArticulo", notNullValue()))
                .andExpect(jsonPath("$.lineas[4].idArticulo", nullValue()))
                .andExpect(jsonPath("$.lineas[4].idProducto", notNullValue()));
    }

    @Test
    void laPortadaEsPublicaPeroLaApiNo() throws Exception {
        mvc.perform(get("/demo")).andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mvc.perform(get("/api/productos")).andExpect(status().isUnauthorized());
    }

    @Test
    void elUsuarioDeLaPortadaEntra() throws Exception {
        mvc.perform(formLogin().user("demo").password("demo-bar-costes"))
                .andExpect(authenticated().withUsername("demo"));
    }

    private int contar(String tabla) {
        return jdbc.queryForObject("SELECT count(*) FROM " + tabla, Integer.class);
    }
}
