package com.barcostes.bar_costes.comun;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Define el "reloj" de la aplicación como un bean de Spring.
 *
 * ¿Por qué no llamar directamente a LocalDate.now()?
 *  1. Testabilidad: en los tests podemos sustituir este Clock por uno fijo
 *     (Clock.fixed(...)) y decidir qué día es "hoy".
 *  2. Zona horaria explícita: LocalDate.now() usa la zona del servidor. Si mañana
 *     se despliega en un servidor en UTC, entre las 00:00 y la 01:00 de Madrid
 *     "hoy" sería todavía el día anterior y el precio vigente sería otro.
 *
 * La zona se lee de application.properties (app.zona-horaria) y, si no está,
 * usa Europe/Madrid (valor por defecto tras los dos puntos en @Value).
 */
@Configuration
public class ConfiguracionTiempo {

    @Bean
    public Clock clock(@Value("${app.zona-horaria:Europe/Madrid}") String zona) {
        return Clock.system(ZoneId.of(zona));
    }
}
