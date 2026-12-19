package com.barcostes.bar_costes.comun;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * La app publicada (perfil prod) no deja ver ni tocar nada sin iniciar sesión.
 * Las credenciales del test se pasan como propiedades; en Render llegan por variables de entorno.
 */
@SpringBootTest(properties = {
        "app.acceso.usuario=encargado",
        "app.acceso.contrasena=contrasena-de-prueba",
        "app.acceso.clave-recordar=clave-de-prueba-de-al-menos-32-caracteres",
        "server.servlet.session.cookie.secure=false",
        // La misma BD de local y CI; en Render llega por DB_HOST, DB_PORT... (render.yaml).
        "DB_HOST=localhost", "DB_PORT=5433", "DB_NAME=bar_costes", "DB_USER=postgres", "DB_PASSWORD=dev" })
@ActiveProfiles("prod")
@AutoConfigureMockMvc
@Transactional
class SeguridadProduccionTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void laApiSinSesionDa401() throws Exception {
        mvc.perform(get("/api/productos"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void lasPantallasSinSesionLlevanAlLogin() throws Exception {
        // Como un navegador: pide HTML.
        mvc.perform(get("/recetas/1").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("/login")));
    }

    @Test
    void laSaludYElLoginSonPublicos() throws Exception {
        mvc.perform(get("/salud")).andExpect(status().isOk());
        mvc.perform(get("/login")).andExpect(status().isOk());
    }

    @Test
    void conLaContrasenaBuenaSeEntraYSeRecuerda() throws Exception {
        mvc.perform(formLogin().user("encargado").password("contrasena-de-prueba"))
                .andExpect(authenticated().withUsername("encargado"))
                .andExpect(cookie().exists("remember-me"));
    }

    @Test
    void conLaContrasenaMalaNoSeEntra() throws Exception {
        mvc.perform(formLogin().user("encargado").password("otra-cosa"))
                .andExpect(unauthenticated());
    }

    @Test
    void conSesionLaApiResponde() throws Exception {
        mvc.perform(get("/api/productos").with(user("encargado")))
                .andExpect(status().isOk());
    }

    @Test
    void unPostSinTokenCsrfSeRechaza() throws Exception {
        mvc.perform(post("/api/proveedores").with(user("encargado"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Proveedor CSRF\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void unPostConTokenCsrfPasaLaSeguridad() throws Exception {
        // Puede dar 201 o 400 según la validación del cuerpo; lo que importa es que no sea 401/403.
        int codigo = mvc.perform(post("/api/proveedores").with(user("encargado")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Proveedor CSRF\"}"))
                .andReturn().getResponse().getStatus();
        org.assertj.core.api.Assertions.assertThat(codigo).isNotIn(401, 403);
    }

    @Test
    void elFrontendRecibeLaCookieCsrf() throws Exception {
        mvc.perform(get("/api/productos").with(user("encargado")))
                .andExpect(cookie().exists("XSRF-TOKEN"));
    }
}
