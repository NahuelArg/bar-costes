package com.barcostes.bar_costes.comun.web;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * Quién puede entrar en la app.
 *
 * - Perfil "prod" (la app publicada en internet): hay que iniciar sesión para TODO,
 *   salvo la página de login y /salud (la usa Render para saber si la app está viva).
 * - Cualquier otro perfil (tu PC y los tests): todo abierto, como hasta ahora.
 *
 * Trade-off: un solo usuario compartido (configurado por variables de entorno) en vez de
 * una tabla de usuarios. Es lo mínimo para no dejar los costes del bar a la vista de
 * cualquiera; cuando hagan falta usuarios distintos o permisos, se añade una tabla.
 */
@Configuration
public class SeguridadConfig {

    private static final Logger log = LoggerFactory.getLogger(SeguridadConfig.class);

    /** Cuánto dura el "recuérdame": así en el móvil no hay que meter la contraseña cada día. */
    private static final Duration DURACION_RECORDAR = Duration.ofDays(30);

    @Configuration
    @Profile("prod")
    @EnableConfigurationProperties(AccesoProperties.class)
    static class Produccion {

        @Bean
        PasswordEncoder passwordEncoder() {
            // {bcrypt} por defecto; admite otros formatos si algún día se migra.
            return PasswordEncoderFactories.createDelegatingPasswordEncoder();
        }

        @Bean
        UserDetailsService usuarios(AccesoProperties acceso, PasswordEncoder encoder) {
            // La contraseña se cifra al arrancar: en memoria no queda en claro dentro del usuario.
            return new InMemoryUserDetailsManager(User.withUsername(acceso.usuario())
                    .password(encoder.encode(acceso.contrasena()))
                    .roles("ADMIN")
                    .build());
        }

        @Bean
        SecurityFilterChain seguridadProduccion(HttpSecurity http, AccesoProperties acceso,
                UserDetailsService usuarios) {
            http
                .authorizeHttpRequests(peticion -> peticion
                        .requestMatchers("/salud", "/login", "/error").permitAll()
                        .anyRequest().authenticated())
                // Página de login de Spring Security; tras entrar vuelve a la pantalla que se pidió.
                .formLogin(login -> login.defaultSuccessUrl("/", false))
                .logout(salir -> salir.logoutSuccessUrl("/login?logout"))
                .rememberMe(recordar -> recordar
                        .key(acceso.claveRecordar())
                        .userDetailsService(usuarios)
                        .alwaysRemember(true)
                        .tokenValiditySeconds((int) DURACION_RECORDAR.toSeconds()))
                // La API responde 401 en vez de redirigir al login: el frontend (fetch) no sabe
                // qué hacer con un HTML de login, pero sí con un 401 (lleva al usuario a /login).
                .exceptionHandling(errores -> errores.defaultAuthenticationEntryPointFor(
                        new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        PathPatternRequestMatcher.pathPattern("/api/**")))
                // CSRF (Cross-Site Request Forgery, falsificación de peticiones entre sitios):
                // como la sesión va en una cookie, otra web podría intentar hacer un POST en tu
                // nombre. spa() deja el token en la cookie XSRF-TOKEN y el frontend lo devuelve
                // en la cabecera X-XSRF-TOKEN en cada POST/PUT/DELETE.
                .csrf(csrf -> csrf.spa());
            return http.build();
        }
    }

    @Configuration
    @Profile("!prod")
    static class Desarrollo {

        @Bean
        SecurityFilterChain seguridadAbierta(HttpSecurity http) {
            log.warn("Seguridad DESACTIVADA (perfil distinto de prod): no publiques la app así en internet.");
            http
                .authorizeHttpRequests(peticion -> peticion.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable());
            return http.build();
        }

        /** Evita que Spring Boot cree un usuario con contraseña aleatoria que nadie usa. */
        @Bean
        UserDetailsService sinUsuarios() {
            return new InMemoryUserDetailsManager();
        }
    }
}
