package com.barcostes.bar_costes.lectura;

import java.util.Base64;
import java.util.List;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaBase64ImageSource;
import com.anthropic.models.beta.messages.BetaBase64PdfSource;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaJsonOutputFormat;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.barcostes.bar_costes.comun.ServicioNoDisponibleException;

import tools.jackson.databind.json.JsonMapper;

/**
 * "Adaptador" (adapter) que implementa LectorDocumentos con la API de Claude.
 *
 * Es la ÚNICA clase que sabe que detrás hay Claude: el resto del código solo conoce
 * la interfaz. Usa el SDK oficial de Anthropic para Java (com.anthropic:anthropic-java).
 *
 * Decisiones:
 *  - Modelo configurable (app.ia.modelo), por defecto claude-opus-5-5: el más fiable
 *    leyendo fotos torcidas o con poca luz. Se puede bajar a otro más barato sin tocar código.
 *  - Salida estructurada con esquema JSON (EsquemaLectura): la respuesta siempre tiene
 *    la forma esperada.
 *  - "fallbacks": si el modelo rechazara la petición (caso muy raro con facturas), la
 *    API reintenta sola con un modelo de respaldo. Necesita el endpoint beta.
 *  - La clave de API se lee de la variable de entorno ANTHROPIC_API_KEY, nunca del código.
 */
@Component
public class ClaudeLectorDocumentos implements LectorDocumentos {

    private static final Logger log = LoggerFactory.getLogger(ClaudeLectorDocumentos.class);

    /**
     * Instrucciones de sistema (system prompt). Están escritas a partir de documentos
     * reales del bar (Makro, Kodeka, Euskal Exclusivas): describen qué buscar y las
     * trampas habituales (precios sin IVA, productos al peso, tamaño en la descripción).
     */
    static final String INSTRUCCIONES = """
            Lees albaranes, facturas y tickets de proveedores de un bar en España y extraes
            los productos comprados para apuntar sus precios.

            Qué extraer:
            - Solo líneas de producto. Ignora portes, recargos, líneas a 0 € y textos legales.
            - Ignora los datos del cliente (nombre, NIF, dirección, cuenta bancaria): no los copies.
            - El proveedor es quien emite el documento, no el bar.

            Precios:
            - precioUnitarioSinIva es el precio de UN formato sin IVA. En estos documentos el
              precio unitario suele ser neto (sin IVA) y el IVA aparece por línea o en el resumen
              (4 %, 10 % o 21 %). Si solo aparece el precio con IVA, quítaselo.
            - Si hay descuento en la línea, usa el precio ya descontado.
            - Si el IVA solo está en el resumen, deduce el de cada línea (alimentación 10 % o 4 %,
              bebidas alcohólicas y desechables 21 %).

            Formato:
            - Productos al peso (cantidad con decimales y precio por kilo, p. ej. "3,556 · 1 KILO ·
              7,94 €"): envase "Kilo", unidadesPorFormato 1, contenidoPorUnidad 1, unidadMedida KG
              y el precio por kilo.
            - El tamaño suele ir en la descripción: "70CL" son 700 ML, "1,85KG" son 1,85 KG,
              "2550G" son 2550 G, "10 LITROS" son 10 L, "TARRO 18 PINTXO" son 18 UNID de 1,
              "25U" o "100UD" son unidades.
            - Si no aparece el tamaño (p. ej. "MARTINI ROJO"), pon contenidoPorUnidad 0,
              unidadMedida "" y explícalo en dudas. No lo inventes.

            Catálogo:
            - Te paso los proveedores, productos y formatos que ya existen. Usa sus ids solo si
              es claramente lo mismo (mismo producto y, para el formato, mismo tamaño). Ante la
              duda, -1: es mejor crear uno nuevo que asignar mal un precio.
            """;

    private final String apiKey;
    private final String modelo;
    private final JsonMapper jsonMapper;
    private volatile AnthropicClient cliente; // se crea al primer uso (lazy)

    public ClaudeLectorDocumentos(@Value("${app.ia.api-key:}") String apiKey,
                                  @Value("${app.ia.modelo:claude-opus-5-5}") String modelo,
                                  JsonMapper jsonMapper) {
        this.apiKey = apiKey;
        this.modelo = modelo;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public LecturaIa leer(byte[] contenido, String tipoMime, String catalogo) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ServicioNoDisponibleException(
                    "La lectura de tickets no está configurada: falta la clave de la API (ANTHROPIC_API_KEY).");
        }

        MessageCreateParams params = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(16000L)
                .system(INSTRUCCIONES)
                // Effort "medium" (el valor por defecto de este modelo, puesto explícito):
                // leer una factura no necesita razonamiento profundo.
                .outputConfig(BetaOutputConfig.builder()
                        .effort(BetaOutputConfig.Effort.MEDIUM)
                        .format(BetaJsonOutputFormat.builder()
                                .schema(esquema())
                                .build())
                        .build())
                // Modelo de respaldo gestionado por la API si este rechaza la petición.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .addUserMessageOfContentBlockParams(List.of(
                        bloqueArchivo(contenido, tipoMime),
                        BetaContentBlockParam.ofText(BetaTextBlockParam.builder()
                                .text("Catálogo existente:\n" + catalogo
                                        + "\n\nExtrae los productos de este documento.")
                                .build())))
                .build();

        BetaMessage respuesta;
        try {
            respuesta = cliente().beta().messages().create(params);
        } catch (AnthropicException e) {
            // Red caída, clave inválida, límite de uso... Se registra el detalle técnico
            // en el log y al usuario se le da un mensaje comprensible.
            log.warn("Error llamando a la API de Claude: {}", e.getMessage());
            throw new ServicioNoDisponibleException(
                    "No se ha podido contactar con el servicio de lectura. Inténtalo de nuevo en un momento.");
        }

        // Comprobar SIEMPRE por qué terminó la respuesta antes de leer el contenido.
        BetaStopReason motivo = respuesta.stopReason().orElse(null);
        if (BetaStopReason.REFUSAL.equals(motivo) || BetaStopReason.MAX_TOKENS.equals(motivo)) {
            log.warn("Lectura no completada: stop_reason={}", motivo);
            throw new LecturaFallidaException(
                    "No se ha podido leer el documento. Prueba con una foto más nítida o apunta los precios a mano.");
        }

        String json = respuesta.content().stream()
                .flatMap(bloque -> bloque.text().stream())
                .map(t -> t.text())
                .collect(Collectors.joining());
        log.info("Documento leído con {}: {} tokens de entrada, {} de salida",
                modelo, respuesta.usage().inputTokens(), respuesta.usage().outputTokens());
        return jsonMapper.readValue(json, LecturaIa.class);
    }

    /** Imagen o PDF codificado en Base64 (texto), que es como viaja dentro del JSON de la petición. */
    private static BetaContentBlockParam bloqueArchivo(byte[] contenido, String tipoMime) {
        String base64 = Base64.getEncoder().encodeToString(contenido);
        if ("application/pdf".equals(tipoMime)) {
            return BetaContentBlockParam.ofDocument(BetaBase64PdfSource.builder().data(base64).build());
        }
        return BetaContentBlockParam.ofImage(BetaBase64ImageSource.builder()
                .data(base64)
                .mediaType(BetaBase64ImageSource.MediaType.of(tipoMime))
                .build());
    }

    private static BetaJsonOutputFormat.Schema esquema() {
        BetaJsonOutputFormat.Schema.Builder b = BetaJsonOutputFormat.Schema.builder();
        EsquemaLectura.LECTURA.forEach((clave, valor) -> b.putAdditionalProperty(clave, JsonValue.from(valor)));
        return b.build();
    }

    /** Cliente creado una sola vez y reutilizado (mantiene las conexiones HTTP abiertas). */
    private AnthropicClient cliente() {
        if (cliente == null) {
            synchronized (this) {
                if (cliente == null) {
                    cliente = AnthropicOkHttpClient.builder().apiKey(apiKey).build();
                }
            }
        }
        return cliente;
    }
}
