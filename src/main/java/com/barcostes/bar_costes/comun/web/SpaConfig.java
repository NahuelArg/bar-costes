package com.barcostes.bar_costes.comun.web;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Sirve el frontend React (compilado dentro del jar, en classpath:/static) desde el
 * mismo servidor que la API: un solo despliegue, un solo dominio y sin CORS.
 *
 * El frontend es una SPA (Single Page Application, aplicación de una sola página):
 * rutas como /recetas/5 no existen como archivo, las resuelve React en el navegador.
 * Por eso, si se pide una ruta que no es un archivo ni de la API, se devuelve
 * index.html; así funciona recargar la página o abrir un enlace directo desde el móvil.
 */
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String ruta, Resource carpeta) throws IOException {
                        Resource archivo = carpeta.createRelative(ruta);
                        if (archivo.exists() && archivo.isReadable()) {
                            return archivo;
                        }
                        // Una API que no existe debe dar 404, no la página de la app.
                        // Un archivo con extensión que no existe (p. ej. /logo.png), también.
                        if (ruta.startsWith("api/") || ruta.contains(".")) {
                            return null;
                        }
                        Resource indice = carpeta.createRelative("index.html");
                        // En local (sin frontend compilado) no hay index.html: 404 normal.
                        return indice.exists() ? indice : null;
                    }
                });
    }
}
