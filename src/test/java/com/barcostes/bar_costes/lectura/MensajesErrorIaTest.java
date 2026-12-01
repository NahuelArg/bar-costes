package com.barcostes.bar_costes.lectura;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Cada error de la API debe dar un mensaje que diga qué hacer (sin llamar a la API). */
class MensajesErrorIaTest {

    @Test
    void sinSaldoDiceQueHayQueAnadirCreditos() {
        // El caso real visto en el log: 400 con "credit balance is too low"
        String m = ClaudeLectorDocumentos.mensajePorEstado(400,
                "400: {\"error\":{\"type\":\"invalid_request_error\",\"message\":\"Your credit balance is too low to access the Anthropic API.\"}}");
        assertThat(m).contains("no tiene saldo").contains("Billing").doesNotContain("Inténtalo de nuevo en un momento");
        assertThat(ClaudeLectorDocumentos.mensajePorEstado(402, "")).contains("no tiene saldo");
    }

    @Test
    void cadaCausaTieneSuMensaje() {
        assertThat(ClaudeLectorDocumentos.mensajePorEstado(401, "")).contains("ANTHROPIC_API_KEY");
        assertThat(ClaudeLectorDocumentos.mensajePorEstado(429, "")).contains("Espera un minuto");
        assertThat(ClaudeLectorDocumentos.mensajePorEstado(529, "overloaded")).contains("saturado");
        assertThat(ClaudeLectorDocumentos.mensajePorEstado(418, "")).contains("código 418");
    }
}
