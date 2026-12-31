package com.barcostes.bar_costes.demo;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Deja la demo con sus datos inventados al arrancar y cada noche: cualquiera puede entrar
 * y editar, así que lo que escriba un visitante dura como mucho un día.
 *
 * BORRA TODAS LAS TABLAS DE NEGOCIO. Dos barreras para que nunca toque los datos del bar:
 *  1. Este bean solo existe con el perfil "demo", cuya URL de BD es fija (application-demo.properties).
 *  2. Antes de borrar pregunta a PostgreSQL en qué base de datos está; si no es la de la demo, falla.
 *
 * Los datos NO son una migración de Flyway a propósito: las migraciones se aplican en
 * todos los entornos, incluida la app del bar.
 */
@Component
@Profile("demo")
@EnableScheduling
class DatosDemo implements SmartInitializingSingleton {

    static final String BASE_DE_DATOS = "bar_costes_demo";

    private static final Logger log = LoggerFactory.getLogger(DatosDemo.class);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaccion;

    DatosDemo(JdbcTemplate jdbc, TransactionTemplate transaccion) {
        this.jdbc = jdbc;
        this.transaccion = transaccion;
    }

    /** Antes de que el servidor web acepte peticiones: nadie ve la demo vacía. */
    @Override
    public void afterSingletonsInstantiated() {
        reiniciar();
    }

    /** Todo en una transacción: si el script falla, se quedan los datos que había. */
    @Scheduled(cron = "0 0 5 * * *", zone = "${app.zona-horaria}")
    void reiniciar() {
        transaccion.executeWithoutResult(estado -> {
            exigirBaseDeDemo(jdbc.queryForObject("SELECT current_database()", String.class));
            jdbc.execute((java.sql.Connection conexion) -> {
                ScriptUtils.executeSqlScript(conexion, new EncodedResource(
                        new ClassPathResource("demo/datos-demo.sql"), StandardCharsets.UTF_8));
                return null;
            });
        });
        log.info("Demo reiniciada con los datos de ejemplo");
    }

    static void exigirBaseDeDemo(String baseDeDatos) {
        if (!BASE_DE_DATOS.equals(baseDeDatos)) {
            throw new IllegalStateException("El perfil demo borra los datos y solo puede usarse con la base "
                    + BASE_DE_DATOS + ", no con " + baseDeDatos);
        }
    }
}
