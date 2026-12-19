package com.barcostes.bar_costes.comun.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Health check (comprobación de salud): Render llama aquí tras cada despliegue y solo
 * manda tráfico a la versión nueva cuando responde 200. Si las migraciones de Flyway
 * fallan, la app no arranca, esto no responde y la versión anterior sigue funcionando.
 */
@RestController
public class SaludController {

    public record Salud(String estado) {
    }

    @GetMapping("/salud")
    public Salud salud() {
        return new Salud("ok");
    }
}
