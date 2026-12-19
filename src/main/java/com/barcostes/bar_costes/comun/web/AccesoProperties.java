package com.barcostes.bar_costes.comun.web;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Credenciales de acceso a la app desplegada (perfil prod).
 *
 * Se leen de variables de entorno (ver application-prod.properties) y NUNCA del código.
 * Gracias a @Validated, si falta alguna o es demasiado corta, la app NO arranca
 * (fail fast / fallar pronto): es mejor un despliegue fallido que una app abierta a internet.
 *
 * @param usuario       nombre con el que se inicia sesión
 * @param contrasena    contraseña en claro tal como llega del entorno; se cifra con BCrypt al arrancar
 * @param claveRecordar secreto con el que se firma la cookie "recuérdame" (remember-me)
 */
@Validated
@ConfigurationProperties(prefix = "app.acceso")
public record AccesoProperties(
        @NotBlank String usuario,
        @NotBlank @Size(min = 10, message = "debe tener al menos 10 caracteres") String contrasena,
        @NotBlank @Size(min = 32, message = "debe tener al menos 32 caracteres") String claveRecordar) {

    /** Para que la contraseña no salga nunca en un log si alguien imprime este objeto. */
    @Override
    public String toString() {
        return "AccesoProperties[usuario=" + usuario + ", contrasena=***, claveRecordar=***]";
    }
}
