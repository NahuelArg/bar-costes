package com.barcostes.bar_costes.demo;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/**
 * /demo: la única página pública de la demo. Explica qué es y entra con un botón, que envía
 * el usuario de prueba al login normal (mismo formulario, mismo token CSRF).
 */
@Configuration
@Profile("demo")
class PortadaDemo {

    /** Cadena aparte solo para /demo: la de producción (SeguridadConfig) no cambia. */
    @Bean
    @Order(1)
    SecurityFilterChain seguridadPortada(HttpSecurity http) {
        http.securityMatcher("/demo")
                .authorizeHttpRequests(peticion -> peticion.anyRequest().permitAll())
                .csrf(csrf -> csrf.spa());
        return http.build();
    }

    @RestController
    @Profile("demo")
    static class Controlador {

        private final com.barcostes.bar_costes.comun.web.AccesoProperties acceso;

        Controlador(com.barcostes.bar_costes.comun.web.AccesoProperties acceso) {
            this.acceso = acceso;
        }

        @GetMapping(path = "/demo", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
        String portada(@RequestAttribute("_csrf") CsrfToken csrf) {
            return PAGINA
                    .replace("{csrfNombre}", csrf.getParameterName())
                    .replace("{csrfValor}", csrf.getToken())
                    .replace("{usuario}", acceso.usuario())
                    .replace("{contrasena}", acceso.contrasena());
        }
    }

    private static final String PAGINA = """
            <!doctype html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1">
              <title>Bar Costes · Live demo</title>
              <style>
                :root { color-scheme: light dark }
                body { font: 17px/1.55 system-ui, sans-serif; margin: 0; background: light-dark(#f4f5f2, #121614);
                       color: light-dark(#1c2321, #e8ecea) }
                main { max-width: 34rem; margin: 0 auto; padding: 2.5rem 1.25rem }
                h1 { margin: 0 0 .5rem; font-size: 1.9rem }
                h2 { font-size: 1.1rem; margin: 2rem 0 .5rem }
                li { margin-bottom: .5rem }
                button { width: 100%; min-height: 56px; border: 0; border-radius: 12px; font: inherit; font-weight: 700;
                         background: light-dark(#1f6f5c, #4fbf9c); color: light-dark(#fff, #0d1f19); cursor: pointer }
                p.nota { color: light-dark(#5b6663, #a3aeaa); font-size: .92rem }
                a { color: inherit }
              </style>
            </head>
            <body><main>
              <h1>Bar Costes</h1>
              <p>Cost control for a small bar: what each pint, tapa and plate really costs, and which
                 supplier is cheaper. The interface is in Spanish because its users are.</p>
              <form method="post" action="/login">
                <input type="hidden" name="{csrfNombre}" value="{csrfValor}">
                <input type="hidden" name="username" value="{usuario}">
                <input type="hidden" name="password" value="{contrasena}">
                <button>Enter the demo</button>
              </form>
              <h2>Three things to try</h2>
              <ol>
                <li><strong>Comparar → Cerveza de barril:</strong> suppliers side by side, and the cost per glass after waste.</li>
                <li><strong>Recetas → Pincho de tortilla:</strong> cost per portion, suggested price and margin.</li>
                <li><strong>Inicio → Leer un ticket:</strong> review a scanned invoice before its prices are saved.</li>
              </ol>
              <p class="nota">All data is made up and resets every night, so feel free to edit anything.
                 Invoice reading returns a fixed sample here; the real app uses the Claude API.</p>
              <p class="nota"><a href="https://github.com/NahuelArg/bar-costes">Source code on GitHub</a></p>
            </main></body>
            </html>
            """;
}
